<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>ER Diagram<#if schema??>: ${schema.name}</#if><#if table??>: ${table.name}</#if> - ${database.databaseName}</title>
    <script src="https://cdn.jsdelivr.net/npm/mermaid@10/dist/mermaid.min.js"></script>
    <style>
        * {
            margin: 0;
            padding: 0;
            box-sizing: border-box;
        }
        
        body {
            font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, Oxygen, Ubuntu, Cantarell, sans-serif;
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
        
        .controls {
            display: flex;
            justify-content: space-between;
            align-items: center;
            padding: 10px 20px;
            background: white;
            border-bottom: 1px solid #ddd;
        }
        
        .zoom-controls {
            display: flex;
            gap: 10px;
            align-items: center;
        }
        
        .zoom-btn {
            background: #667eea;
            color: white;
            border: none;
            padding: 8px 16px;
            border-radius: 4px;
            cursor: pointer;
            font-size: 14px;
            transition: background 0.3s;
        }
        
        .zoom-btn:hover {
            background: #5568d3;
        }
        
        .zoom-btn:disabled {
            background: #ccc;
            cursor: not-allowed;
        }
        
        .zoom-level {
            font-size: 14px;
            color: #666;
            min-width: 80px;
            text-align: center;
        }
        
        .diagram-container {
            flex: 1;
            overflow: auto;
            background: white;
            position: relative;
        }
        
        .diagram-wrapper {
            display: inline-block;
            min-width: 100%;
            min-height: 100%;
            padding: 40px;
            transform-origin: top left;
            transition: transform 0.2s ease;
        }
        
        .mermaid {
            text-align: center;
            display: flex;
            justify-content: center;
            align-items: flex-start;
            width: 100%;
        }
        
        .mermaid svg {
            max-width: 100%;
            height: auto;
            display: block;
            margin: 0 auto;
        }
        
        /* Force more vertical layout for ER diagrams */
        .mermaid svg {
            /* Encourage vertical layout by constraining width */
            max-width: 60%;
            min-width: 400px;
        }
        
        @media (max-width: 768px) {
            .mermaid svg {
                max-width: 100%;
                min-width: auto;
            }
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
        body.dark-theme .controls,
        body.dark-theme .diagram-container {
            background: #2d2d2d;
            border-color: #4a4a4a;
        }
        
        body.dark-theme header {
            background: linear-gradient(135deg, #4a5568 0%, #5a3d7a 100%);
        }
        
        body.dark-theme .zoom-level {
            color: #999;
        }
        
        body.dark-theme #theme-toggle {
            background: #2d2d2d;
            border-color: #4a4a4a;
            color: #e0e0e0;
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
                    ER Diagram
                <#else>
                    <a href="../../index.html">Home</a> / 
                    <a href="schema.html">Schema: ${schema.name}</a> / 
                    ER Diagram
                </#if>
            <#else>
                <a href="../index.html">Home</a> / ER Diagram
            </#if>
        </div>
        
        <header>
            <h1>Entity Relationship Diagram<#if schema??>: ${schema.name}</#if><#if table??>: ${table.name}</#if></h1>
        </header>
        
        <div class="controls">
            <div class="zoom-controls">
                <button class="zoom-btn" id="zoom-out" title="Zoom Out">−</button>
                <span class="zoom-level" id="zoom-level">100%</span>
                <button class="zoom-btn" id="zoom-in" title="Zoom In">+</button>
                <button class="zoom-btn" id="zoom-reset" title="Reset Zoom">Reset</button>
                <button class="zoom-btn" id="zoom-fit" title="Fit to Screen">Fit</button>
            </div>
        </div>
        
        <div class="diagram-container" id="diagram-container">
            <div class="diagram-wrapper" id="diagram-wrapper">
                <div class="mermaid" id="mermaid-diagram" data-diagram="${mermaidDiagram?html}">
${mermaidDiagram}
                </div>
            </div>
        </div>
    </div>
    
    <script>
        // Zoom functionality
        let currentZoom = 1;
        const minZoom = 0.25;
        const maxZoom = 10;
        const zoomStep = 0.25;
        
        const diagramWrapper = document.getElementById('diagram-wrapper');
        const zoomLevel = document.getElementById('zoom-level');
        const zoomInBtn = document.getElementById('zoom-in');
        const zoomOutBtn = document.getElementById('zoom-out');
        const zoomResetBtn = document.getElementById('zoom-reset');
        const zoomFitBtn = document.getElementById('zoom-fit');
        const diagramContainer = document.getElementById('diagram-container');
        
        function updateZoom() {
            diagramWrapper.style.transform = 'scale(' + currentZoom + ')';
            zoomLevel.textContent = Math.round(currentZoom * 100) + '%';
            zoomInBtn.disabled = currentZoom >= maxZoom;
            zoomOutBtn.disabled = currentZoom <= minZoom;
        }
        
        zoomInBtn.addEventListener('click', () => {
            if (currentZoom < maxZoom) {
                currentZoom = Math.min(currentZoom + zoomStep, maxZoom);
                updateZoom();
            }
        });
        
        zoomOutBtn.addEventListener('click', () => {
            if (currentZoom > minZoom) {
                currentZoom = Math.max(currentZoom - zoomStep, minZoom);
                updateZoom();
            }
        });
        
        zoomResetBtn.addEventListener('click', () => {
            currentZoom = 1;
            updateZoom();
        });
        
        zoomFitBtn.addEventListener('click', () => {
            const containerRect = diagramContainer.getBoundingClientRect();
            const wrapperRect = diagramWrapper.getBoundingClientRect();
            const scaleX = containerRect.width / wrapperRect.width;
            const scaleY = containerRect.height / wrapperRect.height;
            currentZoom = Math.min(scaleX, scaleY, 1) * 0.95; // 95% to leave some margin
            updateZoom();
        });
        
        // Mouse wheel zoom
        diagramContainer.addEventListener('wheel', (e) => {
            if (e.ctrlKey || e.metaKey) {
                e.preventDefault();
                const delta = e.deltaY > 0 ? -zoomStep : zoomStep;
                currentZoom = Math.max(minZoom, Math.min(maxZoom, currentZoom + delta));
                updateZoom();
            }
        });
        
        // Initialize Mermaid
        const initMermaid = () => {
            const isDark = document.body.classList.contains('dark-theme');
            mermaid.initialize({ 
                startOnLoad: true,
                theme: isDark ? 'dark' : 'default',
                themeVariables: {
                    primaryColor: '#667eea',
                    primaryTextColor: isDark ? '#e0e0e0' : '#333',
                    primaryBorderColor: '#667eea',
                    lineColor: '#667eea',
                    secondaryColor: isDark ? '#3a3a3a' : '#f8f9fa',
                    tertiaryColor: isDark ? '#4a4a4a' : '#e9ecef'
                }
            });
        };
        
        initMermaid();
        
        // Function to adjust diagram layout for more vertical orientation
        const adjustDiagramLayout = () => {
            const mermaidEl = document.getElementById('mermaid-diagram');
            if (mermaidEl) {
                const svg = mermaidEl.querySelector('svg');
                if (svg) {
                    // Get current dimensions
                    const currentWidth = svg.viewBox ? svg.viewBox.baseVal.width : svg.width.baseVal.value;
                    const currentHeight = svg.viewBox ? svg.viewBox.baseVal.height : svg.height.baseVal.value;
                    
                    // If width is significantly larger than height, adjust to be more vertical
                    if (currentWidth > currentHeight * 1.5) {
                        // Constrain the SVG width to encourage vertical layout
                        svg.style.maxWidth = '60%';
                        svg.style.minWidth = '400px';
                    }
                }
            }
        };
        
        // Adjust layout after Mermaid renders
        const observer = new MutationObserver(() => {
            adjustDiagramLayout();
        });
        
        const mermaidEl = document.getElementById('mermaid-diagram');
        if (mermaidEl) {
            observer.observe(mermaidEl, { childList: true, subtree: true });
            // Also check after a delay to catch async rendering
            setTimeout(adjustDiagramLayout, 1000);
        }
        
        // Update Mermaid theme when theme changes
        const themeToggle = document.getElementById('theme-toggle');
        if (themeToggle) {
            themeToggle.addEventListener('click', () => {
                setTimeout(() => {
                    const isDark = document.body.classList.contains('dark-theme');
                    mermaid.initialize({ 
                        startOnLoad: false,
                        theme: isDark ? 'dark' : 'default',
                        themeVariables: {
                            primaryColor: '#667eea',
                            primaryTextColor: isDark ? '#e0e0e0' : '#333',
                            primaryBorderColor: '#667eea',
                            lineColor: '#667eea',
                            secondaryColor: isDark ? '#3a3a3a' : '#f8f9fa',
                            tertiaryColor: isDark ? '#4a4a4a' : '#e9ecef'
                        }
                    });
                    // Re-render mermaid diagram
                    const mermaidEl = document.getElementById('mermaid-diagram');
                    const definition = mermaidEl.getAttribute('data-diagram') || mermaidEl.textContent.trim();
                    if (definition) {
                        mermaid.render('mermaid-diagram-svg', definition).then(result => {
                            mermaidEl.innerHTML = result.svg;
                            // Adjust layout after re-render
                            setTimeout(adjustDiagramLayout, 100);
                        }).catch(err => {
                            console.error('Mermaid render error:', err);
                        });
                    }
                }, 100);
            });
        }
        
        // Theme management (reuse from app.js if needed)
        const savedTheme = localStorage.getItem('dbdocgen-theme') || 'light';
        if (savedTheme === 'dark') {
            document.body.classList.add('dark-theme');
            document.body.classList.remove('light-theme');
            themeToggle.innerHTML = '☀️';
        }
        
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

