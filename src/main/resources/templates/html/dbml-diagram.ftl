<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>DBML Diagram<#if schema??>: ${schema.name}</#if><#if table??>: ${table.name}</#if> - ${database.databaseName}</title>
    <script type="text/javascript" src="https://unpkg.com/vis-network/standalone/umd/vis-network.min.js"></script>
    <style>
        * {
            margin: 0;
            padding: 0;
            box-sizing: border-box;
        }
        
        body {
            font-family: -apple-system, BlinkSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, sans-serif;
            line-height: 1.6;
            color: #333;
            background: #f5f5f5;
            overflow: hidden;
        }
        
        .container {
            height: 100vh;
            display: flex;
            flex-direction: column;
        }
        
        .breadcrumb {
            padding: 15px 20px;
            background: white;
            border-bottom: 1px solid #ddd;
        }
        
        .breadcrumb a {
            color: #667eea;
            text-decoration: none;
        }
        
        .breadcrumb a:hover {
            text-decoration: underline;
        }
        
        header {
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            color: white;
            padding: 20px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }
        
        h1 {
            font-size: 1.5em;
            margin-bottom: 5px;
        }
        
        .diagram-container {
            flex: 1;
            overflow: auto;
            background: #f5f5f5;
            position: relative;
        }
        
        #dbml-diagram {
            width: 100%;
            height: calc(100vh - 200px);
            min-height: 600px;
            background: white;
            border-radius: 8px;
            box-shadow: 0 2px 8px rgba(0,0,0,0.1);
        }
        
        .dbml-viewer {
            display: flex;
            flex-direction: column;
            height: 100%;
        }
        
        .dbml-tabs {
            display: flex;
            background: #f8f9fa;
            border-bottom: 1px solid #ddd;
            align-items: center;
            justify-content: space-between;
        }
        
        .dbml-tabs-left {
            display: flex;
        }
        
        .dbml-tab {
            padding: 10px 20px;
            cursor: pointer;
            border: none;
            background: transparent;
            font-size: 14px;
            color: #666;
            border-bottom: 2px solid transparent;
        }
        
        .dbml-tab.active {
            color: #667eea;
            border-bottom-color: #667eea;
            background: white;
        }
        
        .copy-button {
            margin-right: 10px;
            padding: 8px 16px;
            background: #667eea;
            color: white;
            border: none;
            border-radius: 4px;
            cursor: pointer;
            font-size: 13px;
            font-weight: 500;
            transition: all 0.3s;
            display: none;
        }
        
        .copy-button:hover {
            background: #5568d3;
        }
        
        .copy-button.active {
            display: block;
        }
        
        .copy-button.copied {
            background: #28a745;
        }
        
        body.dark-theme .copy-button {
            background: #667eea;
        }
        
        body.dark-theme .copy-button:hover {
            background: #5568d3;
        }
        
        body.dark-theme .copy-button.copied {
            background: #28a745;
        }
        
        .dbml-content {
            flex: 1;
            overflow: hidden;
            position: relative;
        }
        
        .dbml-code {
            display: none;
            padding: 20px;
            background: #f8f9fa;
            overflow: auto;
            height: 100%;
            font-family: 'Monaco', 'Courier New', monospace;
            font-size: 13px;
            white-space: pre;
            color: #333;
        }
        
        .dbml-code.active {
            display: block;
        }
        
        body.dark-theme .dbml-code {
            background: #1a1a1a;
            color: #e0e0e0;
        }
        
        body.dark-theme .dbml-tabs {
            background: #2d2d2d;
            border-color: #4a4a4a;
        }
        
        body.dark-theme .dbml-tab {
            color: #999;
        }
        
        body.dark-theme .dbml-tab.active {
            color: #667eea;
            background: #2d2d2d;
        }
        
        /* Loading indicator */
        .loading {
            display: flex;
            justify-content: center;
            align-items: center;
            height: 100%;
            font-size: 18px;
            color: #666;
        }
        
        .loading::after {
            content: '...';
            animation: dots 1.5s steps(4, end) infinite;
        }
        
        @keyframes dots {
            0%, 20% { content: '.'; }
            40% { content: '..'; }
            60%, 100% { content: '...'; }
        }
        
        /* Error message */
        .error {
            padding: 20px;
            background: #fee;
            border: 1px solid #fcc;
            border-radius: 4px;
            color: #c33;
            margin: 20px;
        }
        
        /* Theme toggle */
        .theme-toggle-container {
            position: fixed;
            top: 20px;
            right: 20px;
            z-index: 1000;
        }
        
        #theme-toggle {
            background: white;
            border: 2px solid #ddd;
            border-radius: 50%;
            width: 40px;
            height: 40px;
            font-size: 20px;
            cursor: pointer;
            box-shadow: 0 2px 8px rgba(0,0,0,0.1);
            transition: all 0.3s;
        }
        
        #theme-toggle:hover {
            transform: scale(1.1);
            box-shadow: 0 4px 12px rgba(0,0,0,0.15);
        }
        
        /* Dark theme */
        body.dark-theme {
            background: #1a1a1a;
            color: #e0e0e0;
        }
        
        body.dark-theme .breadcrumb,
        body.dark-theme .diagram-container {
            background: #2d2d2d;
            border-color: #4a4a4a;
        }
        
        body.dark-theme header {
            background: linear-gradient(135deg, #4a5568 0%, #5a3d7a 100%);
        }
        
        body.dark-theme #theme-toggle {
            background: #2d2d2d;
            border-color: #4a4a4a;
            color: #e0e0e0;
        }
        
        body.dark-theme #dbml-diagram {
            background: #2d2d2d;
        }
    </style>
</head>
<body class="light-theme">
    <div class="theme-toggle-container">
        <button id="theme-toggle" title="Switch to dark theme">🌙</button>
    </div>
    
    <div class="container">
        <div class="breadcrumb">
            <#if schema??>
                <#if table??>
                    <a href="../../../../index.html">Home</a> / 
                    <a href="../../schema.html">Schema: ${schema.name}</a> / 
                    <a href="../${table.name}.html">Table: ${table.name}</a> / 
                    DBML Diagram
                <#else>
                    <a href="../../index.html">Home</a> / 
                    <a href="schema.html">Schema: ${schema.name}</a> / 
                    DBML Diagram
                </#if>
            <#else>
                <a href="index.html">Home</a> / DBML Diagram
            </#if>
        </div>
        
        <header>
            <h1>Database Diagram (DBML)<#if schema??>: ${schema.name}</#if><#if table??>: ${table.name}</#if></h1>
        </header>
        
        <div class="diagram-container" id="diagram-container">
            <div class="dbml-viewer">
                <div class="dbml-tabs">
                    <div class="dbml-tabs-left">
                        <button class="dbml-tab active" data-tab="diagram">Diagram</button>
                        <button class="dbml-tab" data-tab="code">DBML Code</button>
                    </div>
                    <button class="copy-button" id="copy-button" title="Copy DBML code to clipboard">Copy</button>
                </div>
                <div class="dbml-content">
                    <div id="dbml-diagram" class="loading">Loading diagram</div>
                    <div class="dbml-code" id="dbml-code"><pre></pre></div>
                </div>
            </div>
        </div>
    </div>
    
    <!-- Store DBML content in a script tag with proper escaping -->
    <script type="text/plain" id="dbml-content-raw">${dbmlContent?html}</script>
    
    <script>
        // DBML content - read from script tag to avoid escaping issues
        let dbmlContentRaw = document.getElementById('dbml-content-raw').textContent;
        
        // Decode HTML entities to normal characters (&quot; -> ", &amp; -> &, etc.)
        function decodeHtmlEntities(text) {
            const textarea = document.createElement('textarea');
            textarea.innerHTML = text;
            return textarea.value;
        }
        
        const dbmlContent = decodeHtmlEntities(dbmlContentRaw);
        
        // Simple DBML parser for visualization
        function parseDbml(dbmlText) {
            const tables = [];
            const relationships = [];
            const lines = dbmlText.split('\n');
            let currentTable = null;
            
            for (let i = 0; i < lines.length; i++) {
                const line = lines[i].trim();
                
                // Skip comments and empty lines
                if (!line || line.startsWith('//')) continue;
                
                // Parse table
                const tableMatch = line.match(/^Table\s+"?([^"{]+)"?\s*\{/);
                if (tableMatch) {
                    const tableName = tableMatch[1].trim();
                    currentTable = {
                        id: tables.length,
                        name: tableName,
                        label: tableName.split('.').pop(), // Use short name for display
                        columns: [],
                        x: Math.random() * 800,
                        y: Math.random() * 600
                    };
                    tables.push(currentTable);
                    continue;
                }
                
                // Parse columns
                if (currentTable && line.match(/^\s*"[^"]+"\s+\w+/)) {
                    const colMatch = line.match(/^\s*"([^"]+)"\s+(\w+(?:\([^)]+\))?)\s*(\[.*\])?/);
                    if (colMatch) {
                        const colName = colMatch[1];
                        const colType = colMatch[2];
                        const constraints = colMatch[3] || '';
                        const isPk = constraints.includes('[pk]');
                        const isFk = constraints.includes('[fk]');
                        currentTable.columns.push({
                            name: colName,
                            type: colType,
                            isPk: isPk,
                            isFk: isFk
                        });
                    }
                    continue;
                }
                
                // Parse relationships
                if (line.startsWith('Ref:')) {
                    const refMatch = line.match(/Ref:\s*"([^"]+)"\.\s*"([^"]+)"\s*>\s*"([^"]+)"\.\s*"([^"]+)"\s*(.*)/);
                    if (refMatch) {
                        relationships.push({
                            fromTable: refMatch[1],
                            fromColumn: refMatch[2],
                            toTable: refMatch[3],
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
            
            return { tables, relationships };
        }
        
        // Initialize DBML diagram with vis.js
        function initDbmlDiagram() {
            const diagramEl = document.getElementById('dbml-diagram');
            const codeEl = document.getElementById('dbml-code').querySelector('pre');
            
            // Show DBML code
            codeEl.textContent = dbmlContent;
            
            try {
                if (typeof vis === 'undefined') {
                    throw new Error('vis.js library not loaded');
                }
                
                const dbmlData = parseDbml(dbmlContent);
                
                if (dbmlData.tables.length === 0) {
                    diagramEl.innerHTML = '<div class="error">No tables found in DBML</div>';
                    return;
                }
                
                // Create nodes
                const nodes = dbmlData.tables.map((table, index) => {
                    const label = table.label + '\n(' + table.columns.length + ' columns)';
                    return {
                        id: index,
                        label: label,
                        title: table.name,
                        shape: 'box',
                        color: {
                            background: '#667eea',
                            border: '#5568d3',
                            highlight: {
                                background: '#764ba2',
                                border: '#667eea'
                            }
                        },
                        font: { color: 'white', size: 14 },
                        margin: 10
                    };
                });
                
                // Create edges from relationships
                const edges = [];
                dbmlData.relationships.forEach((rel, index) => {
                    const fromTable = dbmlData.tables.find(t => 
                        t.name === rel.fromTable || t.name.endsWith('.' + rel.fromTable)
                    );
                    const toTable = dbmlData.tables.find(t => 
                        t.name === rel.toTable || t.name.endsWith('.' + rel.toTable)
                    );
                    
                    if (fromTable && toTable) {
                        edges.push({
                            from: fromTable.id,
                            to: toTable.id,
                            arrows: { to: { enabled: true, scaleFactor: 1.2 } },
                            color: { color: '#999' },
                            label: rel.fromColumn + ' → ' + rel.toColumn,
                            font: { align: 'middle', size: 12 }
                        });
                    }
                });
                
                // Create network
                const data = { nodes: nodes, edges: edges };
                const options = {
                    nodes: {
                        borderWidth: 2,
                        shadow: true,
                        shapeProperties: {
                            borderRadius: 5
                        }
                    },
                    edges: {
                        smooth: {
                            type: 'continuous',
                            roundness: 0.5
                        },
                        font: {
                            color: '#333',
                            size: 12,
                            strokeWidth: 3,
                            strokeColor: '#fff'
                        }
                    },
                    layout: {
                        improvedLayout: true,
                        hierarchical: {
                            enabled: false
                        }
                    },
                    physics: {
                        enabled: true,
                        stabilization: {
                            iterations: 200
                        }
                    },
                    interaction: {
                        dragNodes: true,
                        dragView: true,
                        zoomView: true
                    }
                };
                
                const network = new vis.Network(diagramEl, data, options);
                
            } catch (error) {
                console.error('DBML diagram error:', error);
                diagramEl.className = 'error';
                diagramEl.innerHTML = '<strong>Error rendering DBML diagram:</strong><br>' + 
                    error.message + 
                    '<br><br>You can view the DBML code in the "DBML Code" tab and copy it to <a href="https://dbdiagram.io" target="_blank">dbdiagram.io</a> for visualization.';
            }
        }
        
        // Tab switching
        const copyButton = document.getElementById('copy-button');
        document.querySelectorAll('.dbml-tab').forEach(tab => {
            tab.addEventListener('click', () => {
                const tabName = tab.dataset.tab;
                document.querySelectorAll('.dbml-tab').forEach(t => t.classList.remove('active'));
                document.querySelectorAll('.dbml-code').forEach(c => c.classList.remove('active'));
                tab.classList.add('active');
                
                if (tabName === 'code') {
                    document.getElementById('dbml-code').classList.add('active');
                    document.getElementById('dbml-diagram').style.display = 'none';
                    copyButton.classList.add('active');
                } else {
                    document.getElementById('dbml-code').classList.remove('active');
                    document.getElementById('dbml-diagram').style.display = 'block';
                    copyButton.classList.remove('active');
                }
            });
        });
        
        // Copy to clipboard functionality
        copyButton.addEventListener('click', async () => {
            try {
                await navigator.clipboard.writeText(dbmlContent);
                
                // Visual feedback
                const originalText = copyButton.textContent;
                copyButton.textContent = 'Copied!';
                copyButton.classList.add('copied');
                
                // Reset after 2 seconds
                setTimeout(() => {
                    copyButton.textContent = originalText;
                    copyButton.classList.remove('copied');
                }, 2000);
            } catch (err) {
                // Fallback for older browsers
                const textArea = document.createElement('textarea');
                textArea.value = dbmlContent;
                textArea.style.position = 'fixed';
                textArea.style.left = '-999999px';
                document.body.appendChild(textArea);
                textArea.select();
                
                try {
                    document.execCommand('copy');
                    const originalText = copyButton.textContent;
                    copyButton.textContent = 'Copied!';
                    copyButton.classList.add('copied');
                    setTimeout(() => {
                        copyButton.textContent = originalText;
                        copyButton.classList.remove('copied');
                    }, 2000);
                } catch (fallbackErr) {
                    console.error('Failed to copy:', fallbackErr);
                    alert('Failed to copy to clipboard. Please select and copy manually.');
                } finally {
                    document.body.removeChild(textArea);
                }
            }
        });
        
        // Wait for libraries to load
        window.addEventListener('load', () => {
            setTimeout(initDbmlDiagram, 500);
        });
        
        // Theme management
        const savedTheme = localStorage.getItem('dbdocgen-theme') || 'light';
        if (savedTheme === 'dark') {
            document.body.classList.add('dark-theme');
            document.body.classList.remove('light-theme');
            document.getElementById('theme-toggle').innerHTML = '☀️';
        }
        
        const themeToggle = document.getElementById('theme-toggle');
        themeToggle.addEventListener('click', () => {
            const currentTheme = document.body.classList.contains('dark-theme') ? 'dark' : 'light';
            const newTheme = currentTheme === 'light' ? 'dark' : 'light';
            
            if (newTheme === 'dark') {
                document.body.classList.add('dark-theme');
                document.body.classList.remove('light-theme');
            } else {
                document.body.classList.add('light-theme');
                document.body.classList.remove('dark-theme');
            }
            localStorage.setItem('dbdocgen-theme', newTheme);
            
            themeToggle.innerHTML = newTheme === 'dark' ? '☀️' : '🌙';
            const themeText = newTheme === 'dark' ? 'light' : 'dark';
            themeToggle.setAttribute('title', 'Switch to ' + themeText + ' theme');
        });
    </script>
</body>
</html>