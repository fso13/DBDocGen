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
            this.selectedRelationship = null;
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

            // Remove loading class and text
            this.container.classList.remove('loading');
            this.container.innerHTML = '<div class="dbml-controls"><button class="dbml-control-button" id="reset-view-btn" title="Reset view">Reset View</button></div>';
            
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
                
                // Resize canvas after layout to fit all tables
                this.resizeCanvas(true);
                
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
            // Watch for theme changes - debounced to avoid too many renders
            let renderTimeout;
            const observer = new MutationObserver(() => {
                clearTimeout(renderTimeout);
                renderTimeout = setTimeout(() => {
                    this.render();
                }, 100);
            });
            
            observer.observe(document.body, {
                attributes: true,
                attributeFilter: ['class']
            });
        }

        resizeCanvas(adjustToContent = false) {
            const rect = this.container.getBoundingClientRect();
            const dpr = window.devicePixelRatio || 1;
            
            // Store the actual display size
            this.displayWidth = rect.width;
            this.displayHeight = rect.height;
            
            let canvasWidth = rect.width;
            let canvasHeight = rect.height;
            
            // Calculate minimum canvas size needed for all tables if requested
            if (adjustToContent && this.tables.length > 0) {
                const maxX = Math.max(...this.tables.map(t => t.x + t.width));
                const maxY = Math.max(...this.tables.map(t => t.y + t.height));
                canvasWidth = Math.max(rect.width, maxX + 100);
                canvasHeight = Math.max(rect.height, maxY + 100);
            }
            
            // Set canvas size accounting for device pixel ratio
            // Note: Setting width/height resets the context, so we don't need to reset scale
            this.canvas.width = canvasWidth * dpr;
            this.canvas.height = canvasHeight * dpr;
            
            // Set CSS size
            this.canvas.style.width = canvasWidth + 'px';
            this.canvas.style.height = canvasHeight + 'px';
            
            // Scale context to account for device pixel ratio (only once after resize)
            // Setting canvas.width/height resets the context, so we need to reapply scale
            this.ctx.scale(dpr, dpr);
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
                                const options = refMatch[3] || '';
                                const cardinality = this.parseCardinality(options);
                                relationships.push({
                                    fromSchema: fromParts[0],
                                    fromTable: fromParts[1],
                                    fromColumn: fromParts[2] || fromParts[1],
                                    toSchema: toParts[0],
                                    toTable: toParts[1],
                                    toColumn: toParts[2] || toParts[1],
                                    options: options,
                                    cardinality: cardinality
                                });
                            }
                        }
                    } else {
                        const fromParts = refMatch[1].split('.');
                        const toParts = refMatch[3].split('.');
                        const options = refMatch[5] || '';
                        const cardinality = this.parseCardinality(options);
                        relationships.push({
                            fromSchema: fromParts.length > 1 ? fromParts[0] : null,
                            fromTable: fromParts.length > 1 ? fromParts[1] : fromParts[0],
                            fromColumn: refMatch[2],
                            toSchema: toParts.length > 1 ? toParts[0] : null,
                            toTable: toParts.length > 1 ? toParts[1] : toParts[0],
                            toColumn: refMatch[4],
                            options: options,
                            cardinality: cardinality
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
        
        parseCardinality(options) {
            // Parse cardinality from options like: - < > 1 * 0..1
            // Format examples: "-", "<", ">", "1", "*", "0..1", "1..*"
            const cardMatch = options.match(/([-<>]|\d+\.\.\d+|\d+\.\.\*|\d+|\*)/g);
            if (cardMatch && cardMatch.length >= 2) {
                return {
                    from: cardMatch[0],
                    to: cardMatch[1]
                };
            } else if (cardMatch && cardMatch.length === 1) {
                // Single cardinality applies to both sides
                return {
                    from: '*',
                    to: cardMatch[0]
                };
            }
            // Default: many-to-one
            return {
                from: '*',
                to: '1'
            };
        }

        calculateTableDimensions(table) {
            const ctx = document.createElement('canvas').getContext('2d');
            ctx.font = '14px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
            
            // Calculate header width (table name)
            const headerText = table.schema ? `${table.schema}.${table.name}` : table.name;
            const headerWidth = ctx.measureText(headerText).width;
            
            // Calculate comment width if exists
            let commentWidth = 0;
            if (table.comment) {
                ctx.font = '11px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                commentWidth = ctx.measureText(table.comment).width;
                ctx.font = '14px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
            }
            
            // Calculate column widths (including comments)
            let maxColWidth = 0;
            table.columns.forEach(col => {
                const colText = `${col.name} ${col.type}`;
                let width = ctx.measureText(colText).width;
                if (col.comment) {
                    ctx.font = '10px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    width = Math.max(width, ctx.measureText(col.comment).width);
                    ctx.font = '13px "Monaco", "Courier New", monospace';
                }
                maxColWidth = Math.max(maxColWidth, width);
            });
            
            // Table dimensions
            const padding = 20;
            const headerHeight = 50; // Increased for comment
            const columnHeight = 32; // Increased for comments
            const commentHeight = table.comment ? 20 : 0;
            const totalHeight = headerHeight + commentHeight + (table.columns.length * columnHeight) + padding;
            const totalWidth = Math.max(headerWidth, maxColWidth, commentWidth) + (padding * 2);
            
            table.width = Math.max(200, Math.min(450, totalWidth));
            table.height = totalHeight;
        }

        calculateLayout() {
            // Improved grid layout with spacing based on table sizes
            const cols = Math.ceil(Math.sqrt(this.tables.length));
            const maxWidth = Math.max(...this.tables.map(t => t.width));
            const maxHeight = Math.max(...this.tables.map(t => t.height));
            const spacingX = maxWidth + 300; // Even more spacing between tables
            const spacingY = maxHeight + 300;
            const startX = 150;
            const startY = 150;
            
            // Initial grid placement
            this.tables.forEach((table, index) => {
                const row = Math.floor(index / cols);
                const col = index % cols;
                table.x = startX + col * spacingX;
                table.y = startY + row * spacingY;
            });
            
            // Apply force-directed layout simulation with collision detection
            this.applyForceLayout();
            
            // Resolve any remaining overlaps
            this.resolveOverlaps();
        }

        applyForceLayout() {
            // Improved force-directed layout with size-aware repulsion
            const iterations = 200; // Increased iterations
            const k = Math.sqrt((this.canvas.width * this.canvas.height) / this.tables.length);
            const repulsion = k * 3.0; // Increased repulsion
            const attraction = k / 3;
            const damping = 0.85; // Damping factor to prevent oscillation
            const padding = 50; // Minimum padding between tables
            
            for (let iter = 0; iter < iterations; iter++) {
                // Repulsion between all tables (size-aware)
                for (let i = 0; i < this.tables.length; i++) {
                    let fx = 0, fy = 0;
                    const table1 = this.tables[i];
                    
                    for (let j = 0; j < this.tables.length; j++) {
                        if (i === j) continue;
                        
                        const table2 = this.tables[j];
                        const dx = table1.x - table2.x;
                        const dy = table1.y - table2.y;
                        const dist = Math.sqrt(dx * dx + dy * dy) || 1;
                        
                        // Calculate minimum distance needed (based on table sizes + padding)
                        const minDistX = (table1.width + table2.width) / 2 + padding;
                        const minDistY = (table1.height + table2.height) / 2 + padding;
                        const minDist = Math.max(minDistX, minDistY);
                        
                        // Strong repulsion if too close or overlapping
                        if (dist < minDist) {
                            const force = (minDist - dist) * 1.0; // Increased force
                            fx += (dx / dist) * force;
                            fy += (dy / dist) * force;
                        } else {
                            // Normal repulsion
                            const force = repulsion / (dist * dist);
                            fx += (dx / dist) * force;
                            fy += (dy / dist) * force;
                        }
                    }
                    
                    // Attraction for relationships
                    this.relationships.forEach(rel => {
                        const fromTable = this.findTable(rel.fromSchema, rel.fromTable);
                        const toTable = this.findTable(rel.toSchema, rel.toTable);
                        
                        if (fromTable && toTable) {
                            if (fromTable.id === table1.id) {
                                const dx = toTable.x - fromTable.x;
                                const dy = toTable.y - fromTable.y;
                                const dist = Math.sqrt(dx * dx + dy * dy) || 1;
                            const idealDist = Math.max(
                                (fromTable.width + toTable.width) / 2 + 300,
                                (fromTable.height + toTable.height) / 2 + 300
                            );
                                
                                // Attract if too far, but not too strong
                                if (dist > idealDist) {
                                    const force = attraction * (dist - idealDist) / k;
                                    fx += (dx / dist) * force * 0.15;
                                    fy += (dy / dist) * force * 0.15;
                                }
                            }
                        }
                    });
                    
                    // Apply movement with damping and boundary constraints
                    const moveX = fx * 0.1 * damping;
                    const moveY = fy * 0.1 * damping;
                    
                    // Keep tables within canvas bounds (with padding)
                    // Use the padding variable already declared at the start of the method
                    table1.x = Math.max(padding, Math.min(this.canvas.width - table1.width - padding, table1.x + moveX));
                    table1.y = Math.max(padding, Math.min(this.canvas.height - table1.height - padding, table1.y + moveY));
                }
            }
        }
        
        resolveOverlaps() {
            // Resolve any remaining overlaps by pushing tables apart
            // No overlap is allowed, even partial
            const padding = 50; // Minimum padding between tables
            const maxIterations = 500; // Increased iterations for better resolution
            let iterations = 0;
            let hasOverlaps = true;
            
            while (hasOverlaps && iterations < maxIterations) {
                hasOverlaps = false;
                iterations++;
                
                for (let i = 0; i < this.tables.length; i++) {
                    for (let j = i + 1; j < this.tables.length; j++) {
                        const table1 = this.tables[i];
                        const table2 = this.tables[j];
                        
                        // Check for any overlap (including partial)
                        const overlapX = Math.max(0, Math.min(table1.x + table1.width, table2.x + table2.width) - Math.max(table1.x, table2.x));
                        const overlapY = Math.max(0, Math.min(table1.y + table1.height, table2.y + table2.height) - Math.max(table1.y, table2.y));
                        
                        if (overlapX > 0 && overlapY > 0) {
                            hasOverlaps = true;
                            
                            // Calculate centers
                            const center1X = table1.x + table1.width / 2;
                            const center1Y = table1.y + table1.height / 2;
                            const center2X = table2.x + table2.width / 2;
                            const center2Y = table2.y + table2.height / 2;
                            
                            // Calculate direction to separate
                            let dx = center1X - center2X;
                            let dy = center1Y - center2Y;
                            
                            // If centers are too close, use a default direction
                            if (Math.abs(dx) < 1 && Math.abs(dy) < 1) {
                                dx = 1;
                                dy = 0;
                            }
                            
                            const dist = Math.sqrt(dx * dx + dy * dy) || 1;
                            
                            // Calculate minimum distance needed (including padding)
                            const minDistX = (table1.width + table2.width) / 2 + padding;
                            const minDistY = (table1.height + table2.height) / 2 + padding;
                            const minDist = Math.max(minDistX, minDistY);
                            
                            // Calculate how much to move
                            const currentDist = dist;
                            const moveDistance = (minDist - currentDist) / 2;
                            
                            if (moveDistance > 0) {
                                // Move tables apart along the line connecting their centers
                                const moveX = (dx / dist) * moveDistance;
                                const moveY = (dy / dist) * moveDistance;
                                
                                table1.x += moveX;
                                table1.y += moveY;
                                table2.x -= moveX;
                                table2.y -= moveY;
                            } else {
                                // If still overlapping, push them apart more aggressively
                                const pushX = (dx / dist) * (overlapX / 2 + padding);
                                const pushY = (dy / dist) * (overlapY / 2 + padding);
                                
                                table1.x += pushX;
                                table1.y += pushY;
                                table2.x -= pushX;
                                table2.y -= pushY;
                            }
                            
                            // Keep within reasonable bounds (but allow expansion)
                            const minPadding = 10;
                            table1.x = Math.max(minPadding, table1.x);
                            table1.y = Math.max(minPadding, table1.y);
                            table2.x = Math.max(minPadding, table2.x);
                            table2.y = Math.max(minPadding, table2.y);
                        }
                    }
                }
            }
        }
        
        tablesOverlap(table1, table2) {
            // Check if two tables overlap (even partially)
            // No margin - any overlap is considered an overlap
            return !(
                table1.x + table1.width <= table2.x ||
                table2.x + table2.width <= table1.x ||
                table1.y + table1.height <= table2.y ||
                table2.y + table2.height <= table1.y
            );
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
            
            // Window resize - debounced to avoid too many calls
            let resizeTimeout;
            window.addEventListener('resize', () => {
                clearTimeout(resizeTimeout);
                resizeTimeout = setTimeout(() => {
                    this.resizeCanvas(true);
                    this.render();
                }, 250);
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
                this.selectedRelationship = null; // Deselect relationship
                this.canvas.style.cursor = 'grabbing';
            } else {
                // Check if clicking on a relationship line
                const relationship = this.getRelationshipAt(pos.x, pos.y);
                if (relationship) {
                    this.selectedRelationship = relationship;
                    this.selectedTable = null; // Deselect table
                    this.render(); // Redraw to show selection
                } else {
                    // Start panning
                    this.isDragging = true;
                    this.dragStartX = e.clientX - this.panX;
                    this.dragStartY = e.clientY - this.panY;
                    this.selectedTable = null;
                    this.selectedRelationship = null;
                    this.canvas.style.cursor = 'grabbing';
                    this.render(); // Redraw to clear selections
                }
            }
        }

        onMouseMove(e) {
            // Only move if mouse button is pressed
            if (this.isDraggingTable && this.dragTable) {
                const pos = this.getMousePos(e);
                this.dragTable.x = pos.x - this.dragOffsetX;
                this.dragTable.y = pos.y - this.dragOffsetY;
                this.render();
            } else if (this.isDragging) {
                // Only pan if dragging is active (mouse button is pressed)
                this.panX = e.clientX - this.dragStartX;
                this.panY = e.clientY - this.dragStartY;
                this.render();
            } else {
                // Update cursor based on what's under mouse
                const pos = this.getMousePos(e);
                const table = this.getTableAt(pos.x, pos.y);
                const relationship = this.getRelationshipAt(pos.x, pos.y);
                
                if (table) {
                    this.canvas.style.cursor = 'grab';
                } else if (relationship) {
                    this.canvas.style.cursor = 'pointer';
                } else {
                    this.canvas.style.cursor = 'default';
                }
            }
        }

        onMouseUp(e) {
            this.isDragging = false;
            this.isDraggingTable = false;
            this.dragTable = null;
            
            // Update cursor based on what's under mouse
            const pos = this.getMousePos(e);
            const table = this.getTableAt(pos.x, pos.y);
            const relationship = this.getRelationshipAt(pos.x, pos.y);
            
            if (table) {
                this.canvas.style.cursor = 'grab';
            } else if (relationship) {
                this.canvas.style.cursor = 'pointer';
            } else {
                this.canvas.style.cursor = 'default';
            }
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
        
        getRelationshipAt(x, y) {
            // Check if point is near any relationship line
            const hitDistance = 8; // Distance threshold for clicking on line
            
            for (const rel of this.relationships) {
                const fromTable = this.findTable(rel.fromSchema, rel.fromTable);
                const toTable = this.findTable(rel.toSchema, rel.toTable);
                
                if (!fromTable || !toTable) continue;
                
                const fromY = this.getColumnPosition(fromTable, rel.fromColumn);
                const toY = this.getColumnPosition(toTable, rel.toColumn);
                
                // Determine connection points (same logic as in drawRelationships)
                const fromTableCenterX = fromTable.x + fromTable.width / 2;
                const toTableCenterX = toTable.x + toTable.width / 2;
                
                // Field positions (at table edges)
                let fieldFromX, fieldToX;
                if (toTableCenterX > fromTableCenterX) {
                    // toTable is to the right - connect from right of fromTable to left of toTable
                    fieldFromX = fromTable.x + fromTable.width;
                    fieldToX = toTable.x;
                } else {
                    // toTable is to the left - connect from left of fromTable to right of toTable
                    fieldFromX = fromTable.x;
                    fieldToX = toTable.x + toTable.width;
                }
                
                // Calculate row height for horizontal segments
                const rowHeight = 18;
                
                // Calculate actual connection points with horizontal segments
                let actualFromX, actualToX;
                if (toTableCenterX > fromTableCenterX) {
                    actualFromX = fieldFromX + rowHeight;
                    actualToX = fieldToX - rowHeight;
                } else {
                    actualFromX = fieldFromX - rowHeight;
                    actualToX = fieldToX + rowHeight;
                }
                
                // Check if point is near the line path (check all segments)
                // Check horizontal segment from field
                if (this.isPointNearSegment(x, y, fieldFromX, fromY, actualFromX, fromY, hitDistance)) {
                    return rel;
                }
                // Check main path
                if (this.isPointNearLine(x, y, actualFromX, fromY, actualToX, toY, hitDistance)) {
                    return rel;
                }
                // Check horizontal segment to field
                if (this.isPointNearSegment(x, y, actualToX, toY, fieldToX, toY, hitDistance)) {
                    return rel;
                }
            }
            
            return null;
        }
        
        isPointNearLine(px, py, x1, y1, x2, y2, threshold) {
            // For orthogonal lines, check distance to each segment
            // Calculate path segments (same logic as calculateOrthogonalPath)
            const dx = x2 - x1;
            const dy = y2 - y1;
            
            // If distance is very short, check direct line
            if (Math.abs(dx) < 20 && Math.abs(dy) < 20) {
                const dist = Math.sqrt((px - x1) * (px - x1) + (py - y1) * (py - y1));
                return dist <= threshold;
            }
            
            // Check distance to each segment of the orthogonal path
            if (Math.abs(dx) > Math.abs(dy)) {
                // Horizontal first, then vertical
                const midX = x2;
                const midY = y1;
                
                // Check horizontal segment
                if (this.isPointNearSegment(px, py, x1, y1, midX, midY, threshold)) {
                    return true;
                }
                // Check vertical segment
                if (this.isPointNearSegment(px, py, midX, midY, x2, y2, threshold)) {
                    return true;
                }
            } else {
                // Vertical first, then horizontal
                const midX = x1;
                const midY = y2;
                
                // Check vertical segment
                if (this.isPointNearSegment(px, py, x1, y1, midX, midY, threshold)) {
                    return true;
                }
                // Check horizontal segment
                if (this.isPointNearSegment(px, py, midX, midY, x2, y2, threshold)) {
                    return true;
                }
            }
            
            return false;
        }
        
        isPointNearSegment(px, py, x1, y1, x2, y2, threshold) {
            // Calculate distance from point to line segment
            const dx = x2 - x1;
            const dy = y2 - y1;
            const lengthSq = dx * dx + dy * dy;
            
            if (lengthSq === 0) {
                // Segment is a point
                const dist = Math.sqrt((px - x1) * (px - x1) + (py - y1) * (py - y1));
                return dist <= threshold;
            }
            
            // Calculate projection of point onto line segment
            const t = Math.max(0, Math.min(1, ((px - x1) * dx + (py - y1) * dy) / lengthSq));
            const projX = x1 + t * dx;
            const projY = y1 + t * dy;
            
            // Calculate distance from point to projection
            const dist = Math.sqrt((px - projX) * (px - projX) + (py - projY) * (py - projY));
            return dist <= threshold;
        }

        render() {
            if (this.animationFrame) {
                cancelAnimationFrame(this.animationFrame);
            }
            
            this.animationFrame = requestAnimationFrame(() => {
                // Reset transform to identity matrix to avoid accumulation
                this.ctx.setTransform(1, 0, 0, 1, 0, 0);
                
                // Clear the entire canvas
                this.ctx.clearRect(0, 0, this.canvas.width, this.canvas.height);
                
                // Fill with dark background
                const isDarkTheme = document.body.classList.contains('dark-theme');
                this.ctx.fillStyle = isDarkTheme ? '#1a1a1a' : '#1a1a1a';
                this.ctx.fillRect(0, 0, this.canvas.width, this.canvas.height);
                
                // Apply transforms: DPR scale, then user scale, then pan
                const dpr = window.devicePixelRatio || 1;
                this.ctx.scale(dpr, dpr);
                this.ctx.scale(this.scale, this.scale);
                this.ctx.translate(this.panX, this.panY);
                
                // First pass: calculate column positions without drawing
                this.tables.forEach(table => {
                    this.calculateColumnPositions(table);
                });
                
                // Draw relationships first (behind tables) using calculated positions
                this.drawRelationships();
                
                // Draw tables on top
                this.tables.forEach(table => {
                    this.drawTable(table);
                });
            });
        }

        calculateColumnPositions(table) {
            // Calculate and store column positions
            if (!table.columnPositions) {
                table.columnPositions = {};
            }
            
            const headerHeight = 50;
            const commentHeight = table.comment ? 20 : 0;
            const columnStartY = table.y + headerHeight + commentHeight;
            const baseColumnHeight = 18; // Base height per column
            
            let currentY = columnStartY;
            
            table.columns.forEach((col, index) => {
                // Store column Y position (center of column row)
                table.columnPositions[col.name] = currentY + (baseColumnHeight / 2);
                
                // Move to next column
                currentY += baseColumnHeight;
                // Add extra space if column has comment
                if (col.comment) {
                    currentY += 14; // Extra space for comment
                }
            });
        }
        
        getColumnPosition(table, columnName) {
            // Use stored column positions
            if (table.columnPositions && table.columnPositions[columnName] !== undefined) {
                return table.columnPositions[columnName];
            }
            
            // Fallback: calculate position if not yet calculated
            this.calculateColumnPositions(table);
            return table.columnPositions[columnName] || table.y + table.height / 2;
        }
        
        drawRelationships() {
            this.relationships.forEach(rel => {
                const fromTable = this.findTable(rel.fromSchema, rel.fromTable);
                const toTable = this.findTable(rel.toSchema, rel.toTable);
                
                if (!fromTable || !toTable) return;
                
                // Check if this relationship is selected
                const isSelected = this.selectedRelationship === rel;
                
                // Get Y positions of the actual columns involved in the relationship
                const fromY = this.getColumnPosition(fromTable, rel.fromColumn);
                const toY = this.getColumnPosition(toTable, rel.toColumn);
                
                // Determine which side of each table to connect from/to
                // If toTable is to the right of fromTable, connect from right side of fromTable to left side of toTable
                // If toTable is to the left of fromTable, connect from left side of fromTable to right side of toTable
                const fromTableCenterX = fromTable.x + fromTable.width / 2;
                const toTableCenterX = toTable.x + toTable.width / 2;
                
                // Calculate row height for horizontal segments
                const rowHeight = 18; // Base height per column row
                
                // Field positions (at table edges)
                let fieldFromX, fieldToX;
                if (toTableCenterX > fromTableCenterX) {
                    // toTable is to the right - connect from right of fromTable to left of toTable
                    fieldFromX = fromTable.x + fromTable.width;
                    fieldToX = toTable.x;
                } else {
                    // toTable is to the left - connect from left of fromTable to right of toTable
                    fieldFromX = fromTable.x;
                    fieldToX = toTable.x + toTable.width;
                }
                
                // Calculate actual connection points with horizontal segments
                // Horizontal segment extends from field position outward (away from table)
                let actualFromX, actualToX;
                if (toTableCenterX > fromTableCenterX) {
                    // Line goes from right side of fromTable to left side of toTable
                    // Start: horizontal segment from field going right (away from table)
                    actualFromX = fieldFromX + rowHeight;
                    // End: horizontal segment to field coming from left (away from table)
                    actualToX = fieldToX - rowHeight;
                } else {
                    // Line goes from left side of fromTable to right side of toTable
                    // Start: horizontal segment from field going left (away from table)
                    actualFromX = fieldFromX - rowHeight;
                    // End: horizontal segment to field coming from right (away from table)
                    actualToX = fieldToX + rowHeight;
                }
                
                // Use different color and width for selected relationship
                if (isSelected) {
                    // Draw multi-layer glow effect for selected line
                    // Layer 1: Outer glow (semi-transparent, thick)
                    this.ctx.strokeStyle = 'rgba(52, 152, 219, 0.3)'; // Semi-transparent blue
                    this.ctx.lineWidth = 10;
                    this.ctx.setLineDash([]);
                    this.drawOrthogonalLineWithHorizontalSegments(fieldFromX, fromY, actualFromX, fromY, actualToX, toY, fieldToX, toY, rowHeight);
                    
                    // Layer 2: Middle glow (more opaque)
                    this.ctx.strokeStyle = 'rgba(52, 152, 219, 0.6)';
                    this.ctx.lineWidth = 7;
                    this.drawOrthogonalLineWithHorizontalSegments(fieldFromX, fromY, actualFromX, fromY, actualToX, toY, fieldToX, toY, rowHeight);
                    
                    // Layer 3: Main line (bright and solid)
                    this.ctx.strokeStyle = '#5dade2'; // Bright cyan
                    this.ctx.lineWidth = 4;
                    this.drawOrthogonalLineWithHorizontalSegments(fieldFromX, fromY, actualFromX, fromY, actualToX, toY, fieldToX, toY, rowHeight);
                    
                    // Layer 4: Inner highlight (very bright)
                    this.ctx.strokeStyle = '#ffffff'; // White highlight
                    this.ctx.lineWidth = 2;
                    this.drawOrthogonalLineWithHorizontalSegments(fieldFromX, fromY, actualFromX, fromY, actualToX, toY, fieldToX, toY, rowHeight);
                } else {
                    this.ctx.strokeStyle = '#5dade2'; // Light blue for normal
                    this.ctx.lineWidth = 2;
                    this.ctx.setLineDash([]);
                    // Draw line with horizontal segments at start and end
                    this.drawOrthogonalLineWithHorizontalSegments(fieldFromX, fromY, actualFromX, fromY, actualToX, toY, fieldToX, toY, rowHeight);
                }
                
                // Draw arrowhead at the end (at the field position, not at table edge)
                const arrowLength = isSelected ? 12 : 10;
                const arrowAngleRad = Math.PI / 6;
                
                // Determine arrow direction based on connection side
                // Arrow should point towards the field (inward)
                let arrowAngle;
                if (toTableCenterX > fromTableCenterX) {
                    arrowAngle = Math.PI; // Pointing left (towards field)
                } else {
                    arrowAngle = 0; // Pointing right (towards field)
                }
                
                // Draw arrowhead with glow effect if selected
                if (isSelected) {
                    // Outer glow for arrow
                    this.ctx.beginPath();
                    this.ctx.moveTo(fieldToX, toY);
                    this.ctx.lineTo(
                        fieldToX - (arrowLength + 2) * Math.cos(arrowAngle - arrowAngleRad),
                        toY - (arrowLength + 2) * Math.sin(arrowAngle - arrowAngleRad)
                    );
                    this.ctx.lineTo(
                        fieldToX - (arrowLength + 2) * Math.cos(arrowAngle + arrowAngleRad),
                        toY - (arrowLength + 2) * Math.sin(arrowAngle + arrowAngleRad)
                    );
                    this.ctx.closePath();
                    this.ctx.fillStyle = 'rgba(52, 152, 219, 0.4)';
                    this.ctx.fill();
                }
                
                // Main arrow (at field position)
                this.ctx.beginPath();
                this.ctx.moveTo(fieldToX, toY);
                this.ctx.lineTo(
                    fieldToX - arrowLength * Math.cos(arrowAngle - arrowAngleRad),
                    toY - arrowLength * Math.sin(arrowAngle - arrowAngleRad)
                );
                this.ctx.lineTo(
                    fieldToX - arrowLength * Math.cos(arrowAngle + arrowAngleRad),
                    toY - arrowLength * Math.sin(arrowAngle + arrowAngleRad)
                );
                this.ctx.closePath();
                this.ctx.fillStyle = isSelected ? '#5dade2' : '#5dade2';
                this.ctx.fill();
                
                // Inner highlight for selected arrow
                if (isSelected) {
                    this.ctx.beginPath();
                    this.ctx.moveTo(fieldToX, toY);
                    this.ctx.lineTo(
                        fieldToX - (arrowLength - 2) * Math.cos(arrowAngle - arrowAngleRad),
                        toY - (arrowLength - 2) * Math.sin(arrowAngle - arrowAngleRad)
                    );
                    this.ctx.lineTo(
                        fieldToX - (arrowLength - 2) * Math.cos(arrowAngle + arrowAngleRad),
                        toY - (arrowLength - 2) * Math.sin(arrowAngle + arrowAngleRad)
                    );
                    this.ctx.closePath();
                    this.ctx.fillStyle = '#ffffff';
                    this.ctx.fill();
                }
                
                // Draw cardinality labels
                const cardinality = rel.cardinality || { from: '*', to: '1' };
                const isDarkTheme = document.body.classList.contains('dark-theme');
                
                // Draw "from" cardinality (near fromTable, on the line)
                if (isSelected) {
                    // Highlighted style for selected relationship
                    this.ctx.fillStyle = '#ffffff';
                    this.ctx.font = 'bold 14px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    // Add text shadow for better visibility
                    this.ctx.shadowColor = '#3498db';
                    this.ctx.shadowBlur = 8;
                } else {
                    this.ctx.fillStyle = isDarkTheme ? '#e0e0e0' : '#ffffff';
                    this.ctx.font = 'bold 12px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    this.ctx.shadowBlur = 0;
                }
                this.ctx.textBaseline = 'middle';
                
                // Position cardinality based on connection side
                // Place cardinality on the horizontal segments near the field
                if (toTableCenterX > fromTableCenterX) {
                    // Line goes from right side of fromTable
                    this.ctx.textAlign = 'right';
                    this.ctx.fillText(cardinality.from, fieldFromX - (isSelected ? 10 : 8), fromY);
                    // Line goes to left side of toTable
                    this.ctx.textAlign = 'left';
                    this.ctx.fillText(cardinality.to, fieldToX + (isSelected ? 10 : 8), toY);
                } else {
                    // Line goes from left side of fromTable
                    this.ctx.textAlign = 'left';
                    this.ctx.fillText(cardinality.from, fieldFromX + (isSelected ? 10 : 8), fromY);
                    // Line goes to right side of toTable
                    this.ctx.textAlign = 'right';
                    this.ctx.fillText(cardinality.to, fieldToX - (isSelected ? 10 : 8), toY);
                }
                
                // Reset shadow
                if (isSelected) {
                    this.ctx.shadowBlur = 0;
                }
                
                // Draw relationship label in the middle of the actual line path
                // Calculate the middle point on the actual path (considering horizontal segments and main path)
                let labelX, labelY;
                
                // Calculate middle point on the main path (between actualFromX and actualToX)
                const mainPathMidX = (actualFromX + actualToX) / 2;
                const mainPathMidY = (fromY + toY) / 2;
                
                // Determine which segment the middle point is on
                const dx = actualToX - actualFromX;
                const dy = toY - fromY;
                
                // Calculate total path length to find the middle point
                // rowHeight is already declared above (line 1010)
                const horizontalSegmentLength = rowHeight;
                const mainPathLength = Math.sqrt(dx * dx + dy * dy);
                const totalPathLength = horizontalSegmentLength * 2 + mainPathLength;
                const middlePoint = totalPathLength / 2;
                
                // Determine where the middle point falls on the path
                // Prefer placing label on main path (between tables) rather than on horizontal segments
                let labelAngle = 0; // Angle of the line at label position
                
                if (mainPathLength > horizontalSegmentLength * 2) {
                    // Main path is long enough - place label on main path
                    const t = 0.5; // Middle of main path
                    labelX = actualFromX + dx * t;
                    labelY = fromY + dy * t;
                    // Calculate angle along the main path
                    if (Math.abs(dx) > Math.abs(dy)) {
                        // Mainly horizontal
                        labelAngle = (dx > 0) ? 0 : Math.PI;
                    } else {
                        // Mainly vertical
                        labelAngle = (dy > 0) ? Math.PI / 2 : -Math.PI / 2;
                    }
                } else if (middlePoint <= horizontalSegmentLength) {
                    // Middle is on first horizontal segment
                    const t = middlePoint / horizontalSegmentLength;
                    labelX = fieldFromX + (actualFromX - fieldFromX) * t;
                    labelY = fromY;
                    // Horizontal segment - angle is 0 or PI
                    labelAngle = (actualFromX > fieldFromX) ? 0 : Math.PI;
                } else if (middlePoint <= horizontalSegmentLength + mainPathLength) {
                    // Middle is on main path
                    const t = (middlePoint - horizontalSegmentLength) / mainPathLength;
                    labelX = actualFromX + dx * t;
                    labelY = fromY + dy * t;
                    // Calculate angle along the main path
                    if (Math.abs(dx) > Math.abs(dy)) {
                        // Mainly horizontal
                        labelAngle = (dx > 0) ? 0 : Math.PI;
                    } else {
                        // Mainly vertical
                        labelAngle = (dy > 0) ? Math.PI / 2 : -Math.PI / 2;
                    }
                } else {
                    // Middle is on last horizontal segment
                    const t = (middlePoint - horizontalSegmentLength - mainPathLength) / horizontalSegmentLength;
                    labelX = actualToX + (fieldToX - actualToX) * t;
                    labelY = toY;
                    // Horizontal segment - angle is 0 or PI
                    labelAngle = (fieldToX > actualToX) ? 0 : Math.PI;
                }
                
                // Use relationship name or column names
                const label = rel.options && rel.options.includes('name:') 
                    ? rel.options.match(/name:\s*['"]?([^'"]+)['"]?/)?.[1] || `${rel.fromColumn} → ${rel.toColumn}`
                    : `${rel.fromColumn} → ${rel.toColumn}`;
                
                // Draw label along the line
                this.ctx.save(); // Save current context state
                
                // For vertical lines, keep text horizontal for better readability
                // Only rotate for horizontal and diagonal lines
                const isVertical = Math.abs(labelAngle) > Math.PI / 4 && Math.abs(labelAngle) < 3 * Math.PI / 4;
                
                if (isVertical) {
                    // For vertical lines, keep text horizontal but place it on the line
                    // Draw background for better readability
                    this.ctx.fillStyle = isDarkTheme ? 'rgba(26, 26, 26, 0.9)' : 'rgba(255, 255, 255, 0.9)';
                    const textMetrics = this.ctx.measureText(label);
                    const textWidth = textMetrics.width;
                    const textHeight = 14;
                    const padding = 4;
                    this.ctx.fillRect(labelX - textWidth / 2 - padding, labelY - textHeight / 2 - padding, textWidth + padding * 2, textHeight + padding * 2);
                    
                    // Draw text horizontally
                    this.ctx.fillStyle = isDarkTheme ? '#b0b0b0' : '#333333';
                    this.ctx.font = '11px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    this.ctx.textAlign = 'center';
                    this.ctx.textBaseline = 'middle';
                    this.ctx.fillText(label, labelX, labelY);
                } else {
                    // For horizontal and diagonal lines, rotate text along the line
                    this.ctx.translate(labelX, labelY);
                    this.ctx.rotate(labelAngle);
                    
                    // Draw background for better readability
                    this.ctx.fillStyle = isDarkTheme ? 'rgba(26, 26, 26, 0.9)' : 'rgba(255, 255, 255, 0.9)';
                    const textMetrics = this.ctx.measureText(label);
                    const textWidth = textMetrics.width;
                    const textHeight = 14;
                    const padding = 4;
                    this.ctx.fillRect(-textWidth / 2 - padding, -textHeight / 2 - padding, textWidth + padding * 2, textHeight + padding * 2);
                    
                    // Draw text
                    this.ctx.fillStyle = isDarkTheme ? '#b0b0b0' : '#333333';
                    this.ctx.font = '11px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    this.ctx.textAlign = 'center';
                    this.ctx.textBaseline = 'middle';
                    this.ctx.fillText(label, 0, 0);
                }
                
                this.ctx.restore(); // Restore context state
            });
        }
        
        drawOrthogonalLineWithHorizontalSegments(fieldFromX, fieldFromY, actualFromX, actualFromY, actualToX, actualToY, fieldToX, fieldToY, rowHeight) {
            // Draw a line that starts and ends with horizontal segments equal to row height
            const radius = 8; // Corner radius
            
            this.ctx.beginPath();
            
            // Start from field position
            this.ctx.moveTo(fieldFromX, fieldFromY);
            
            // Draw horizontal segment from field to actual start point
            this.ctx.lineTo(actualFromX, actualFromY);
            
            // Draw main path between actual start and end points
            const path = this.calculateOrthogonalPath(actualFromX, actualFromY, actualToX, actualToY);
            
            // Draw the main path
            for (let i = 0; i < path.length - 1; i++) {
                const current = path[i];
                const next = path[i + 1];
                
                if (i === 0) {
                    // First segment - draw to first intermediate point
                    const dx = next.x - current.x;
                    const dy = next.y - current.y;
                    if (Math.abs(dx) > Math.abs(dy)) {
                        // Horizontal first
                        this.ctx.lineTo(next.x, current.y);
                    } else {
                        // Vertical first
                        this.ctx.lineTo(current.x, next.y);
                    }
                } else {
                    // Check if we need a corner
                    const prev = path[i - 1];
                    const prevDx = current.x - prev.x;
                    const prevDy = current.y - prev.y;
                    const nextDx = next.x - current.x;
                    const nextDy = next.y - current.y;
                    
                    const prevIsHorizontal = Math.abs(prevDx) > Math.abs(prevDy);
                    const nextIsHorizontal = Math.abs(nextDx) > Math.abs(nextDy);
                    
                    if (prevIsHorizontal !== nextIsHorizontal) {
                        // Direction change - draw rounded corner
                        this.drawRoundedCorner(prev, current, next, radius);
                    } else {
                        // Continue in same direction
                        if (nextIsHorizontal) {
                            this.ctx.lineTo(next.x, current.y);
                        } else {
                            this.ctx.lineTo(current.x, next.y);
                        }
                    }
                }
            }
            
            // Draw to actual end point
            const last = path[path.length - 1];
            if (last.x !== actualToX || last.y !== actualToY) {
                this.ctx.lineTo(actualToX, actualToY);
            }
            
            // Draw horizontal segment from actual end point to field
            this.ctx.lineTo(fieldToX, fieldToY);
            
            this.ctx.stroke();
        }
        
        drawOrthogonalLine(fromX, fromY, toX, toY) {
            // Draw a line with 90-degree angles and rounded corners
            // Can have multiple bends if needed
            const radius = 8; // Corner radius
            
            this.ctx.beginPath();
            this.ctx.moveTo(fromX, fromY);
            
            // Calculate path with multiple 90-degree turns
            const path = this.calculateOrthogonalPath(fromX, fromY, toX, toY);
            
            // If path has only 2 points, it's a straight line - draw directly
            if (path.length === 2) {
                this.ctx.lineTo(toX, toY);
                this.ctx.stroke();
                return;
            }
            
            // Draw the path with rounded corners
            for (let i = 0; i < path.length - 1; i++) {
                const current = path[i];
                const next = path[i + 1];
                
                if (i === 0) {
                    // First segment - draw to first intermediate point
                    const dx = next.x - current.x;
                    const dy = next.y - current.y;
                    if (Math.abs(dx) > Math.abs(dy)) {
                        // Horizontal first
                        this.ctx.lineTo(next.x, current.y);
                    } else {
                        // Vertical first
                        this.ctx.lineTo(current.x, next.y);
                    }
                } else {
                    // Check if we need a corner
                    const prev = path[i - 1];
                    const prevDx = current.x - prev.x;
                    const prevDy = current.y - prev.y;
                    const nextDx = next.x - current.x;
                    const nextDy = next.y - current.y;
                    
                    const prevIsHorizontal = Math.abs(prevDx) > Math.abs(prevDy);
                    const nextIsHorizontal = Math.abs(nextDx) > Math.abs(nextDy);
                    
                    if (prevIsHorizontal !== nextIsHorizontal) {
                        // Direction change - draw rounded corner
                        this.drawRoundedCorner(prev, current, next, radius);
                    } else {
                        // Continue in same direction
                        if (nextIsHorizontal) {
                            this.ctx.lineTo(next.x, current.y);
                        } else {
                            this.ctx.lineTo(current.x, next.y);
                        }
                    }
                }
            }
            
            // Draw to final point
            const last = path[path.length - 1];
            if (last.x !== toX || last.y !== toY) {
                this.ctx.lineTo(toX, toY);
            }
            
            this.ctx.stroke();
        }
        
        drawRoundedCorner(prev, corner, next, radius) {
            // Draw a rounded 90-degree corner
            const prevDx = corner.x - prev.x;
            const prevDy = corner.y - prev.y;
            const nextDx = next.x - corner.x;
            const nextDy = next.y - corner.y;
            
            const prevIsHorizontal = Math.abs(prevDx) > Math.abs(prevDy);
            const nextIsHorizontal = Math.abs(nextDx) > Math.abs(nextDy);
            
            if (prevIsHorizontal && !nextIsHorizontal) {
                // Horizontal to vertical
                const dirX = prevDx > 0 ? 1 : -1;
                const dirY = nextDy > 0 ? 1 : -1;
                
                // Line to corner (before rounding)
                const cornerX = corner.x - dirX * radius;
                this.ctx.lineTo(cornerX, corner.y);
                
                // Rounded corner
                this.ctx.quadraticCurveTo(corner.x, corner.y, corner.x, corner.y + dirY * radius);
                
                // Line from corner (after rounding)
                const cornerY = next.y - dirY * radius;
                this.ctx.lineTo(corner.x, cornerY);
                
                // Start next segment
                this.ctx.quadraticCurveTo(corner.x, next.y, corner.x + dirX * radius, next.y);
            } else if (!prevIsHorizontal && nextIsHorizontal) {
                // Vertical to horizontal
                const dirX = nextDx > 0 ? 1 : -1;
                const dirY = prevDy > 0 ? 1 : -1;
                
                // Line to corner (before rounding)
                const cornerY = corner.y - dirY * radius;
                this.ctx.lineTo(corner.x, cornerY);
                
                // Rounded corner
                this.ctx.quadraticCurveTo(corner.x, corner.y, corner.x + dirX * radius, corner.y);
                
                // Line from corner (after rounding)
                const cornerX = next.x - dirX * radius;
                this.ctx.lineTo(cornerX, corner.y);
                
                // Start next segment
                this.ctx.quadraticCurveTo(next.x, corner.y, next.x, corner.y + dirY * radius);
            } else {
                // Same direction (shouldn't happen, but fallback)
                this.ctx.lineTo(next.x, next.y);
            }
        }
        
        calculateOrthogonalPath(fromX, fromY, toX, toY) {
            // Calculate a path with 90-degree turns
            // Rules:
            // 1. No fake bends (no unnecessary intermediate points)
            // 2. Never reverse direction (if going right, never go left; if going down, never go up)
            // 3. If fields are aligned (same X or same Y), use direct connection
            // 4. If fields are on the same side of tables, prefer direct connection
            const path = [{ x: fromX, y: fromY }];
            const dx = toX - fromX;
            const dy = toY - fromY;
            const alignmentThreshold = 10; // Consider aligned if within 10 pixels
            
            // If distance is very short, use direct connection
            if (Math.abs(dx) < 20 && Math.abs(dy) < 20) {
                path.push({ x: toX, y: toY });
                return path;
            }
            
            // Check if fields are vertically aligned (same X coordinate)
            // This happens when both fields are on the same side (both left or both right)
            if (Math.abs(dx) < alignmentThreshold) {
                // Fields are vertically aligned - use direct vertical line
                path.push({ x: toX, y: toY });
                return path;
            }
            
            // Check if fields are horizontally aligned (same Y coordinate)
            // This happens when both fields are at the same height
            if (Math.abs(dy) < alignmentThreshold) {
                // Fields are horizontally aligned - use direct horizontal line
                path.push({ x: toX, y: toY });
                return path;
            }
            
            // Fields are not aligned - need to make a turn
            // Choose direction based on which distance is larger
            // But ensure we connect directly to the target field's coordinate
            if (Math.abs(dx) > Math.abs(dy)) {
                // Horizontal distance is larger - go horizontal first, then vertical
                // Connect to target's X coordinate first, then to target's Y
                path.push({ x: toX, y: fromY }); // Horizontal segment (maintains Y)
                path.push({ x: toX, y: toY }); // Vertical segment to target (maintains X)
            } else {
                // Vertical distance is larger - go vertical first, then horizontal
                // Connect to target's Y coordinate first, then to target's X
                path.push({ x: fromX, y: toY }); // Vertical segment (maintains X)
                path.push({ x: toX, y: toY }); // Horizontal segment to target (maintains Y)
            }
            
            return path;
        }

        drawTable(table) {
            const isSelected = this.selectedTable === table;
            const isDarkTheme = document.body.classList.contains('dark-theme');
            
            // Use dark grey background for tables (similar to the image)
            const tableBgColor = isDarkTheme ? '#3a3a3a' : '#f5f5f5';
            const headerBgColor = isDarkTheme ? '#4a4a4a' : '#e0e0e0';
            
            // Table shadow
            this.ctx.shadowColor = isDarkTheme ? 'rgba(0, 0, 0, 0.5)' : 'rgba(0, 0, 0, 0.2)';
            this.ctx.shadowBlur = 10;
            this.ctx.shadowOffsetX = 2;
            this.ctx.shadowOffsetY = 2;
            
            // Table background
            this.ctx.fillStyle = isSelected 
                ? (isDarkTheme ? '#4a5a6a' : '#e8f4f8')
                : tableBgColor;
            this.ctx.strokeStyle = isSelected ? '#667eea' : (isDarkTheme ? '#5a5a5a' : '#ccc');
            this.ctx.lineWidth = isSelected ? 3 : 1;
            
            this.ctx.fillRect(table.x, table.y, table.width, table.height);
            this.ctx.strokeRect(table.x, table.y, table.width, table.height);
            
            // Reset shadow
            this.ctx.shadowColor = 'transparent';
            this.ctx.shadowBlur = 0;
            this.ctx.shadowOffsetX = 0;
            this.ctx.shadowOffsetY = 0;
            
            // Header
            this.ctx.fillStyle = headerBgColor;
            this.ctx.fillRect(table.x, table.y, table.width, 50);
            
            // Table name
            this.ctx.fillStyle = isDarkTheme ? '#e0e0e0' : '#333';
            this.ctx.font = 'bold 14px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
            this.ctx.textAlign = 'left';
            this.ctx.textBaseline = 'middle';
            const headerText = table.schema ? `${table.schema}.${table.name}` : table.name;
            this.ctx.fillText(headerText, table.x + 10, table.y + 20);
            
            // Table comment if exists
            if (table.comment) {
                this.ctx.fillStyle = isDarkTheme ? '#b0b0b0' : '#666';
                this.ctx.font = '11px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                this.ctx.textBaseline = 'middle';
                // Truncate comment if too long
                let commentText = table.comment;
                const maxWidth = table.width - 20;
                if (this.ctx.measureText(commentText).width > maxWidth) {
                    while (this.ctx.measureText(commentText + '...').width > maxWidth && commentText.length > 0) {
                        commentText = commentText.slice(0, -1);
                    }
                    commentText += '...';
                }
                this.ctx.fillText(commentText, table.x + 10, table.y + 38);
            }
            
            // Columns
            let y = table.y + (table.comment ? 70 : 60);
            this.ctx.font = '13px "Monaco", "Courier New", monospace';
            
            table.columns.forEach((col, index) => {
                // Column background (alternating)
                if (index % 2 === 0) {
                    this.ctx.fillStyle = isDarkTheme ? '#323232' : '#fafafa';
                    this.ctx.fillRect(table.x + 1, y - 16, table.width - 2, 32);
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
                
                // Column comment if exists
                if (col.comment) {
                    this.ctx.fillStyle = isDarkTheme ? '#888' : '#999';
                    this.ctx.font = '10px -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif';
                    this.ctx.textBaseline = 'middle';
                    let commentText = col.comment;
                    const maxWidth = table.width - 20;
                    if (this.ctx.measureText(commentText).width > maxWidth) {
                        while (this.ctx.measureText(commentText + '...').width > maxWidth && commentText.length > 0) {
                            commentText = commentText.slice(0, -1);
                        }
                        commentText += '...';
                    }
                    this.ctx.fillText(commentText, table.x + 10, y + 14);
                    this.ctx.font = '13px "Monaco", "Courier New", monospace';
                    y += 14; // Extra space for comment
                }
                
                y += 18;
            });
            
            // Border between header and columns
            this.ctx.strokeStyle = isDarkTheme ? '#5a5a5a' : '#ddd';
            this.ctx.lineWidth = 1;
            this.ctx.beginPath();
            this.ctx.moveTo(table.x, table.y + 50);
            this.ctx.lineTo(table.x + table.width, table.y + 50);
            this.ctx.stroke();
        }

        resetView() {
            // Recalculate layout to ensure tables are properly positioned
            this.calculateLayout();
            
            // Calculate bounding box of all tables
            if (this.tables.length === 0) {
                this.scale = 1;
                this.panX = 0;
                this.panY = 0;
                this.render();
                return;
            }
            
            let minX = Infinity, minY = Infinity, maxX = -Infinity, maxY = -Infinity;
            this.tables.forEach(table => {
                minX = Math.min(minX, table.x);
                minY = Math.min(minY, table.y);
                maxX = Math.max(maxX, table.x + table.width);
                maxY = Math.max(maxY, table.y + table.height);
            });
            
            // Add padding around content
            const padding = 100;
            const contentWidth = maxX - minX + padding * 2;
            const contentHeight = maxY - minY + padding * 2;
            
            // Get canvas size
            const rect = this.container.getBoundingClientRect();
            const canvasWidth = rect.width;
            const canvasHeight = rect.height;
            
            // Calculate scale to fit content
            const scaleX = canvasWidth / contentWidth;
            const scaleY = canvasHeight / contentHeight;
            this.scale = Math.min(scaleX, scaleY, 1); // Don't zoom in more than 1x
            
            // Center the content
            const scaledWidth = contentWidth * this.scale;
            const scaledHeight = contentHeight * this.scale;
            this.panX = (canvasWidth - scaledWidth) / 2 - (minX - padding) * this.scale;
            this.panY = (canvasHeight - scaledHeight) / 2 - (minY - padding) * this.scale;
            
            // Resize canvas to fit content
            this.resizeCanvas(true);
            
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
