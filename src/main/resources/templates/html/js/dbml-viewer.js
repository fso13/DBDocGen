/**
 * DBML Diagram Viewer
 * Advanced visualization similar to dbdiagram.io
 * 
 * Features:
 * - Table cards with columns displayed inside
 * - Foreign key relationships with arrows
 * - Zoom and pan functionality
 * - Auto-layout with force-directed graph
 * - Interactive table selection
 */

(function() {
    'use strict';

    class DbmlViewer {
        constructor(containerId, dbmlContent) {
            this.container = document.getElementById(containerId);
            this.dbmlContent = dbmlContent;
            this.tables = [];
            this.relationships = [];
            this.canvas = null;
            this.ctx = null;
            this.scale = 1;
            this.panX = 0;
            this.panY = 0;
            this.isDragging = false;
            this.dragStartX = 0;
            this.dragStartY = 0;
            this.selectedTable = null;
            this.isDraggingTable = false;
            this.dragTable = null;
            this.dragOffsetX = 0;
            this.dragOffsetY = 0;
            this.animationFrame = null;
            
            this.init();
        }

        init() {
            if (!this.container) {
                console.error('Container not found');
                return;
            }

            // Create canvas
            this.canvas = document.createElement('canvas');
            this.canvas.style.width = '100%';
            this.canvas.style.height = '100%';
            this.canvas.style.display = 'block';
            this.canvas.style.cursor = 'grab';
            this.container.appendChild(this.canvas);
            
            this.ctx = this.canvas.getContext('2d');
            this.resizeCanvas();
            
            // Parse DBML
            try {
                const parsed = this.parseDbml(this.dbmlContent);
                this.tables = parsed.tables;
                this.relationships = parsed.relationships;
                
                if (this.tables.length === 0) {
                    this.showError('No tables found in DBML content');
                    return;
                }
                
                // Calculate initial layout
                this.calculateLayout();
                
                // Setup event listeners
                this.setupEventListeners();
                
                // Start render loop
                this.render();
                
                // Listen for theme changes
                this.setupThemeListener();
            } catch (error) {
                console.error('Error initializing DBML viewer:', error);
                this.showError('Error parsing DBML: ' + error.message);
            }
        }
        
        showError(message) {
            this.container.innerHTML = `
                <div style="padding: 40px; text-align: center; color: #c33;">
                    <strong>Error:</strong><br>
                    ${message}<br><br>
                    You can view the DBML code in the "DBML Code" tab and copy it to 
                    <a href="https://dbdiagram.io" target="_blank">dbdiagram.io</a> for visualization.
                </div>
            `;
        }
        
        setupThemeListener() {
            // Watch for theme changes
            const observer = new MutationObserver(() => {
                this.render();
            });
            
            observer.observe(document.body, {
                attributes: true,
                attributeFilter: ['class']
            });
        }

        resizeCanvas() {
            const rect = this.container.getBoundingClientRect();
            const dpr = window.devicePixelRatio || 1;
            
            // Store the actual display size
            this.displayWidth = rect.width;
            this.displayHeight = rect.height;
            
            // Set canvas size accounting for device pixel ratio
            this.canvas.width = rect.width * dpr;
            this.canvas.height = rect.height * dpr;
            
            // Scale context to account for device pixel ratio
            this.ctx.scale(dpr, dpr);
            
            // Set CSS size to actual display size
            this.canvas.style.width = rect.width + 'px';
            this.canvas.style.height = rect.height + 'px';
        }

        parseDbml(dbmlText) {
            const tables = [];
            const relationships = [];
            const lines = dbmlText.split('\n');
            let currentTable = null;
            let currentSchema = null;
            
            for (let i = 0; i < lines.length; i++) {
                let line = lines[i].trim();
                
                // Skip comments and empty lines
                if (!line || line.startsWith('//')) continue;
                
                // Parse enum (optional, for reference)
                if (line.startsWith('Enum ')) {
                    // Skip enum definitions for now
                    continue;
                }
                
                // Parse table definition
                // Format: Table "schema.table" { or Table table {
                const tableMatch = line.match(/^Table\s+"?([^"{]+)"?\s*\{/);
                if (tableMatch) {
                    const tableName = tableMatch[1].trim();
                    const parts = tableName.split('.');
                    
                    if (parts.length === 2) {
                        currentSchema = parts[0];
                        currentTable = {
                            id: tables.length,
                            schema: parts[0],
                            name: parts[1],
                            fullName: tableName,
                            columns: [],
                            x: 0,
                            y: 0,
                            width: 0,
                            height: 0,
                            comment: null
                        };
                    } else {
                        currentSchema = null;
                        currentTable = {
                            id: tables.length,
                            schema: null,
                            name: tableName,
                            fullName: tableName,
                            columns: [],
                            x: 0,
                            y: 0,
                            width: 0,
                            height: 0,
                            comment: null
                        };
                    }
                    tables.push(currentTable);
                    continue;
                }
                
                // Parse table note/comment
                if (currentTable && line.startsWith('Note:')) {
                    const noteMatch = line.match(/Note:\s*['"]([^'"]+)['"]/);
                    if (noteMatch) {
                        currentTable.comment = noteMatch[1];
                    }
                    continue;
                }
                
                // Parse columns
                // Format: "column_name" type [constraints] or column_name type [constraints]
                // Also supports: column_name type [pk, not null, default: value, note: 'comment']
                if (currentTable && line && !line.startsWith('Ref:') && line !== '}' && !line.startsWith('Note:')) {
                    // Match column with quoted name and type with optional constraints
                    let colMatch = line.match(/^\s*"([^"]+)"\s+(\S+(?:\([^)]+\))?)(?:\s+(\[[^\]]+\]))?/);
                    if (!colMatch) {
                        // Match column without quotes
                        colMatch = line.match(/^\s*([^\s"\[]+)\s+(\S+(?:\([^)]+\))?)(?:\s+(\[[^\]]+\]))?/);
                    }
                    
                    if (colMatch) {
                        const colName = colMatch[1];
                        const colType = colMatch[2];
                        const constraints = colMatch[3] || '';
                        
                        const column = {
                            name: colName,
                            type: colType,
                            isPk: constraints.includes('[pk]') || constraints.includes('pk') || constraints.includes('primary key'),
                            isFk: constraints.includes('[fk]') || constraints.includes('fk') || constraints.includes('foreign key'),
                            isNotNull: constraints.includes('[not null]') || constraints.includes('not null') || constraints.includes('required'),
                            isUnique: constraints.includes('[unique]') || constraints.includes('unique'),
                            defaultValue: this.extractDefaultValue(constraints),
                            comment: this.extractComment(constraints)
                        };
                        
                        currentTable.columns.push(column);
                    }
                    continue;
                }
                
                // Parse relationships
                // Format: Ref: "schema.table"."column" > "schema.table"."column" [options]
                // Or: Ref: table.column > table.column
                if (line.startsWith('Ref:')) {
                    // Try to match with quotes first
                    let refMatch = line.match(/Ref:\s*"([^"]+)"\.\s*"([^"]+)"\s*>\s*"([^"]+)"\.\s*"([^"]+)"\s*(.*)/);
                    if (!refMatch) {
                        // Try without quotes
                        refMatch = line.match(/Ref:\s*([^.\s]+)\.\s*([^\s>]+)\s*>\s*([^.\s]+)\.\s*([^\s\[\]]+)\s*(.*)/);
                    }
                    if (!refMatch) {
                        // Try with schema.table format
                        refMatch = line.match(/Ref:\s*"?([^"]+)"?\s*>\s*"?([^"]+)"?\s*(.*)/);
                        if (refMatch) {
                            const fromParts = refMatch[1].split('.');
                            const toParts = refMatch[2].split('.');
                            if (fromParts.length >= 2 && toParts.length >= 2) {
                                relationships.push({
                                    fromSchema: fromParts[0],
                                    fromTable: fromParts[1],
                                    fromColumn: fromParts[2] || fromParts[1],
                                    toSchema: toParts[0],
                                    toTable: toParts[1],
                                    toColumn: toParts[2] || toParts[1],
                                    options: refMatch[3] || ''
                                });
                            }
                        }
                    } else {
                        const fromParts = refMatch[1].split('.');
                        const toParts = refMatch[3].split('.');
                        relationships.push({
                            fromSchema: fromParts.length > 1 ? fromParts[0] : null,
                            fromTable: fromParts.length > 1 ? fromParts[1] : fromParts[0],
                            fromColumn: refMatch[2],
                            toSchema: toParts.length > 1 ? toParts[0] : null,
                            toTable: toParts.length > 1 ? toParts[1] : toParts[0],
                            toColumn: refMatch[4],
                            options: refMatch[5] || ''
                        });
                    }
                }
                
                // End of table
                if (line === '}') {
                    currentTable = null;
                }
            }
            
            // Calculate table dimensions
            tables.forEach(table => {
                this.calculateTableDimensions(table);
            });
            
            return { tables, relationships };
        }

        extractDefaultValue(constraints) {
            const match = constraints.match(/default:\s*['"]?([^'",\]]+)['"]?/i);
            return match ? match[1] : null;
        }

        extractComment(constraints) {
            const match = constraints.match(/note:\s*['"]([^'"]+)['"]/i);
            return match ? match[1] : null;
        }

        calculateTableDimensions(table) {
            const ctx = document.createElement('canvas').getContext('2d');
            ctx.font = '14px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
            
            // Calculate header width (table name)
            const headerText = table.schema ? `${table.schema}.${table.name}` : table.name;
            const headerWidth = ctx.measureText(headerText).width;
            
            // Calculate column widths
            let maxColWidth = 0;
            table.columns.forEach(col => {
                const colText = `${col.name} ${col.type}`;
                const width = ctx.measureText(colText).width;
                maxColWidth = Math.max(maxColWidth, width);
            });
            
            // Table dimensions
            const padding = 20;
            const headerHeight = 40;
            const columnHeight = 28;
            const totalHeight = headerHeight + (table.columns.length * columnHeight) + padding;
            const totalWidth = Math.max(headerWidth, maxColWidth) + (padding * 2);
            
            table.width = Math.max(200, Math.min(400, totalWidth));
            table.height = totalHeight;
        }

        calculateLayout() {
            // Simple grid layout for initial positioning
            const cols = Math.ceil(Math.sqrt(this.tables.length));
            const spacing = 350;
            const startX = 100;
            const startY = 100;
            
            this.tables.forEach((table, index) => {
                const row = Math.floor(index / cols);
                const col = index % cols;
                table.x = startX + col * spacing;
                table.y = startY + row * spacing;
            });
            
            // Apply force-directed layout simulation
            this.applyForceLayout();
        }

        applyForceLayout() {
            // Simple force-directed layout
            const iterations = 100;
            const k = Math.sqrt((this.canvas.width * this.canvas.height) / this.tables.length);
            const repulsion = k * 2;
            const attraction = k / 2;
            
            for (let iter = 0; iter < iterations; iter++) {
                // Repulsion between all tables
                for (let i = 0; i < this.tables.length; i++) {
                    let fx = 0, fy = 0;
                    
                    for (let j = 0; j < this.tables.length; j++) {
                        if (i === j) continue;
                        
                        const dx = this.tables[i].x - this.tables[j].x;
                        const dy = this.tables[i].y - this.tables[j].y;
                        const dist = Math.sqrt(dx * dx + dy * dy) || 1;
                        const force = repulsion / (dist * dist);
                        
                        fx += (dx / dist) * force;
                        fy += (dy / dist) * force;
                    }
                    
                    // Attraction for relationships
                    this.relationships.forEach(rel => {
                        const fromTable = this.findTable(rel.fromSchema, rel.fromTable);
                        const toTable = this.findTable(rel.toSchema, rel.toTable);
                        
                        if (fromTable && toTable) {
                            if (fromTable.id === this.tables[i].id) {
                                const dx = toTable.x - fromTable.x;
                                const dy = toTable.y - fromTable.y;
                                const dist = Math.sqrt(dx * dx + dy * dy) || 1;
                                const force = attraction * dist / k;
                                
                                fx += (dx / dist) * force * 0.1;
                                fy += (dy / dist) * force * 0.1;
                            }
                        }
                    });
                    
                    // Apply movement with damping
                    this.tables[i].x += fx * 0.1;
                    this.tables[i].y += fy * 0.1;
                }
            }
        }

        findTable(schema, tableName) {
            return this.tables.find(t => {
                // Match by full name if schema is provided
                if (schema && t.schema) {
                    return t.schema === schema && t.name === tableName;
                }
                // Match by table name only
                if (!schema && !t.schema) {
                    return t.name === tableName;
                }
                // Match by table name if schema doesn't match
                return t.name === tableName;
            });
        }

        setupEventListeners() {
            // Canvas mouse events
            this.canvas.addEventListener('mousedown', (e) => this.onMouseDown(e));
            this.canvas.addEventListener('mousemove', (e) => this.onMouseMove(e));
            this.canvas.addEventListener('mouseup', (e) => this.onMouseUp(e));
            this.canvas.addEventListener('wheel', (e) => this.onWheel(e));
            
            // Touch events for mobile
            this.canvas.addEventListener('touchstart', (e) => this.onTouchStart(e));
            this.canvas.addEventListener('touchmove', (e) => this.onTouchMove(e));
            this.canvas.addEventListener('touchend', (e) => this.onTouchEnd(e));
            
            // Window resize
            window.addEventListener('resize', () => {
                this.resizeCanvas();
                this.render();
            });
        }

        getMousePos(e) {
            const rect = this.canvas.getBoundingClientRect();
            const scale = this.scale || 1;
            return {
                x: (e.clientX - rect.left) / scale - this.panX,
                y: (e.clientY - rect.top) / scale - this.panY
            };
        }

        onMouseDown(e) {
            const pos = this.getMousePos(e);
            const table = this.getTableAt(pos.x, pos.y);
            
            if (table) {
                this.isDraggingTable = true;
                this.dragTable = table;
                this.dragOffsetX = pos.x - table.x;
                this.dragOffsetY = pos.y - table.y;
                this.selectedTable = table;
                this.canvas.style.cursor = 'grabbing';
            } else {
                this.isDragging = true;
                this.dragStartX = e.clientX - this.panX;
                this.dragStartY = e.clientY - this.panY;
                this.canvas.style.cursor = 'grabbing';
            }
        }

        onMouseMove(e) {
            if (this.isDraggingTable && this.dragTable) {
                const pos = this.getMousePos(e);
                this.dragTable.x = pos.x - this.dragOffsetX;
                this.dragTable.y = pos.y - this.dragOffsetY;
                this.render();
            } else if (this.isDragging) {
                this.panX = e.clientX - this.dragStartX;
                this.panY = e.clientY - this.dragStartY;
                this.render();
            } else {
                const pos = this.getMousePos(e);
                const table = this.getTableAt(pos.x, pos.y);
                this.canvas.style.cursor = table ? 'pointer' : 'grab';
            }
        }

        onMouseUp(e) {
            this.isDragging = false;
            this.isDraggingTable = false;
            this.dragTable = null;
            this.canvas.style.cursor = 'grab';
        }

        onWheel(e) {
            e.preventDefault();
            const delta = e.deltaY > 0 ? 0.9 : 1.1;
            const newScale = Math.max(0.3, Math.min(2, this.scale * delta));
            
            const rect = this.canvas.getBoundingClientRect();
            const mouseX = e.clientX - rect.left;
            const mouseY = e.clientY - rect.top;
            
            const worldX = (mouseX / this.scale) - this.panX;
            const worldY = (mouseY / this.scale) - this.panY;
            
            this.scale = newScale;
            
            this.panX = (mouseX / this.scale) - worldX;
            this.panY = (mouseY / this.scale) - worldY;
            
            this.render();
        }

        onTouchStart(e) {
            if (e.touches.length === 1) {
                const touch = e.touches[0];
                const pos = this.getMousePos(touch);
                const table = this.getTableAt(pos.x, pos.y);
                
                if (table) {
                    this.isDraggingTable = true;
                    this.dragTable = table;
                    this.dragOffsetX = pos.x - table.x;
                    this.dragOffsetY = pos.y - table.y;
                } else {
                    this.isDragging = true;
                    this.dragStartX = touch.clientX - this.panX;
                    this.dragStartY = touch.clientY - this.panY;
                }
            }
            e.preventDefault();
        }

        onTouchMove(e) {
            if (e.touches.length === 1) {
                const touch = e.touches[0];
                
                if (this.isDraggingTable && this.dragTable) {
                    const pos = this.getMousePos(touch);
                    this.dragTable.x = pos.x - this.dragOffsetX;
                    this.dragTable.y = pos.y - this.dragOffsetY;
                    this.render();
                } else if (this.isDragging) {
                    this.panX = touch.clientX - this.dragStartX;
                    this.panY = touch.clientY - this.dragStartY;
                    this.render();
                }
            }
            e.preventDefault();
        }

        onTouchEnd(e) {
            this.isDragging = false;
            this.isDraggingTable = false;
            this.dragTable = null;
        }

        getTableAt(x, y) {
            for (let i = this.tables.length - 1; i >= 0; i--) {
                const table = this.tables[i];
                if (x >= table.x && x <= table.x + table.width &&
                    y >= table.y && y <= table.y + table.height) {
                    return table;
                }
            }
            return null;
        }

        render() {
            if (this.animationFrame) {
                cancelAnimationFrame(this.animationFrame);
            }
            
            this.animationFrame = requestAnimationFrame(() => {
                this.ctx.clearRect(0, 0, this.canvas.width, this.canvas.height);
                
                // Apply transform
                this.ctx.save();
                this.ctx.scale(this.scale, this.scale);
                this.ctx.translate(this.panX, this.panY);
                
                // Draw relationships first (behind tables)
                this.drawRelationships();
                
                // Draw tables
                this.tables.forEach(table => {
                    this.drawTable(table);
                });
                
                this.ctx.restore();
            });
        }

        drawRelationships() {
            this.relationships.forEach(rel => {
                const fromTable = this.findTable(rel.fromSchema, rel.fromTable);
                const toTable = this.findTable(rel.toSchema, rel.toTable);
                
                if (!fromTable || !toTable) return;
                
                // Calculate connection points (right side of from table, left side of to table)
                const fromX = fromTable.x + fromTable.width;
                const fromY = fromTable.y + 40 + 14; // Header height + half column height
                const toX = toTable.x;
                const toY = toTable.y + 40 + 14;
                
                // Draw curved line for better visualization
                const midX = (fromX + toX) / 2;
                const controlY = Math.min(fromY, toY) - 50;
                
                const isDarkTheme = document.body.classList.contains('dark-theme');
                this.ctx.strokeStyle = isDarkTheme ? '#666' : '#999';
                this.ctx.lineWidth = 2;
                this.ctx.setLineDash([]);
                
                // Draw curved path
                this.ctx.beginPath();
                this.ctx.moveTo(fromX, fromY);
                this.ctx.quadraticCurveTo(midX, controlY, toX, toY);
                this.ctx.stroke();
                
                // Draw arrowhead at the end
                const dx = toX - midX;
                const dy = toY - controlY;
                const angle = Math.atan2(dy, dx);
                const arrowLength = 12;
                const arrowAngle = Math.PI / 6;
                
                this.ctx.beginPath();
                this.ctx.moveTo(toX, toY);
                this.ctx.lineTo(
                    toX - arrowLength * Math.cos(angle - arrowAngle),
                    toY - arrowLength * Math.sin(angle - arrowAngle)
                );
                this.ctx.lineTo(
                    toX - arrowLength * Math.cos(angle + arrowAngle),
                    toY - arrowLength * Math.sin(angle + arrowAngle)
                );
                this.ctx.closePath();
                this.ctx.fillStyle = isDarkTheme ? '#666' : '#999';
                this.ctx.fill();
                
                // Draw relationship label if space allows
                if (Math.abs(toY - fromY) > 30) {
                    this.ctx.fillStyle = isDarkTheme ? '#999' : '#666';
                    this.ctx.font = '11px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    this.ctx.textAlign = 'center';
                    this.ctx.textBaseline = 'middle';
                    const label = `${rel.fromColumn} → ${rel.toColumn}`;
                    this.ctx.fillText(label, midX, controlY - 10);
                }
            });
        }

        drawTable(table) {
            const isSelected = this.selectedTable === table;
            const isDarkTheme = document.body.classList.contains('dark-theme');
            
            // Table shadow
            this.ctx.shadowColor = isDarkTheme ? 'rgba(0, 0, 0, 0.5)' : 'rgba(0, 0, 0, 0.2)';
            this.ctx.shadowBlur = 10;
            this.ctx.shadowOffsetX = 2;
            this.ctx.shadowOffsetY = 2;
            
            // Table background
            this.ctx.fillStyle = isSelected 
                ? (isDarkTheme ? '#2a3a5a' : '#f0f4ff')
                : (isDarkTheme ? '#2d2d2d' : '#ffffff');
            this.ctx.strokeStyle = isSelected ? '#667eea' : (isDarkTheme ? '#4a4a4a' : '#ddd');
            this.ctx.lineWidth = isSelected ? 3 : 2;
            
            this.ctx.fillRect(table.x, table.y, table.width, table.height);
            this.ctx.strokeRect(table.x, table.y, table.width, table.height);
            
            // Reset shadow
            this.ctx.shadowColor = 'transparent';
            this.ctx.shadowBlur = 0;
            this.ctx.shadowOffsetX = 0;
            this.ctx.shadowOffsetY = 0;
            
            // Header
            this.ctx.fillStyle = '#667eea';
            this.ctx.fillRect(table.x, table.y, table.width, 40);
            
            // Table name
            this.ctx.fillStyle = '#ffffff';
            this.ctx.font = 'bold 14px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
            this.ctx.textAlign = 'left';
            this.ctx.textBaseline = 'middle';
            const headerText = table.schema ? `${table.schema}.${table.name}` : table.name;
            this.ctx.fillText(headerText, table.x + 10, table.y + 20);
            
            // Columns
            let y = table.y + 50;
            this.ctx.font = '13px "Monaco", "Courier New", monospace';
            
            table.columns.forEach((col, index) => {
                // Column background (alternating)
                if (index % 2 === 0) {
                    this.ctx.fillStyle = isDarkTheme ? '#252525' : '#f9f9f9';
                    this.ctx.fillRect(table.x + 1, y - 14, table.width - 2, 28);
                }
                
                // Column name and type
                this.ctx.fillStyle = isDarkTheme ? '#e0e0e0' : '#333';
                let colText = col.name;
                
                // Add icons for constraints
                if (col.isPk) colText = '🔑 ' + colText;
                if (col.isFk) colText = '🔗 ' + colText;
                if (col.isNotNull) colText = colText + ' *';
                
                this.ctx.fillText(colText, table.x + 10, y);
                
                // Column type
                this.ctx.fillStyle = isDarkTheme ? '#999' : '#666';
                this.ctx.font = '11px "Monaco", "Courier New", monospace';
                const typeText = col.type;
                const typeWidth = this.ctx.measureText(typeText).width;
                this.ctx.fillText(typeText, table.x + table.width - typeWidth - 10, y);
                this.ctx.font = '13px "Monaco", "Courier New", monospace';
                
                y += 28;
            });
            
            // Border between header and columns
            this.ctx.strokeStyle = isDarkTheme ? '#4a4a4a' : '#ddd';
            this.ctx.lineWidth = 1;
            this.ctx.beginPath();
            this.ctx.moveTo(table.x, table.y + 40);
            this.ctx.lineTo(table.x + table.width, table.y + 40);
            this.ctx.stroke();
        }

        resetView() {
            this.scale = 1;
            this.panX = 0;
            this.panY = 0;
            this.calculateLayout();
            this.render();
        }
    }

    // Export for use in templates
    try {
        window.DbmlViewer = DbmlViewer;
        console.log('DbmlViewer exported successfully, type:', typeof window.DbmlViewer);
    } catch (e) {
        console.error('Error exporting DbmlViewer:', e);
    }
})();
