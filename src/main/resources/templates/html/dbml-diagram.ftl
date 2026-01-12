<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>DBML Diagram<#if schema??>: ${schema.name}</#if><#if table??>: ${table.name}</#if> - ${database.databaseName}</title>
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
            background: #1a1a1a;
            position: relative;
        }
        
        body.dark-theme .diagram-container {
            background: #1a1a1a;
        }
        
        #dbml-diagram {
            width: 100%;
            height: calc(100vh - 200px);
            min-height: 600px;
            background: #1a1a1a;
            border-radius: 8px;
            box-shadow: 0 2px 8px rgba(0,0,0,0.1);
            position: relative;
            overflow: hidden;
        }
        
        body.dark-theme #dbml-diagram {
            background: #1a1a1a;
        }
        
        #dbml-diagram canvas {
            display: block;
        }
        
        .dbml-controls {
            position: absolute;
            top: 10px;
            right: 10px;
            z-index: 100;
            display: flex;
            gap: 10px;
        }
        
        .dbml-control-button {
            background: white;
            border: 1px solid #ddd;
            border-radius: 4px;
            padding: 8px 12px;
            cursor: pointer;
            font-size: 12px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
            transition: all 0.2s;
        }
        
        .dbml-control-button:hover {
            background: #f0f0f0;
            box-shadow: 0 2px 6px rgba(0,0,0,0.15);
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
                    <div id="dbml-diagram" class="loading">
                        <div class="dbml-controls">
                            <button class="dbml-control-button" id="reset-view-btn" title="Reset view">Reset View</button>
                        </div>
                        Loading diagram...
                    </div>
                    <div class="dbml-code" id="dbml-code"><pre></pre></div>
                </div>
            </div>
        </div>
    </div>
    
    <!-- Store DBML content in a script tag with proper escaping -->
    <script type="text/plain" id="dbml-content-raw">${dbmlContent?no_esc}</script>
    
    <#if dbmlViewerScript??>
    <!-- DBML Viewer Script -->
    <script>
console.log('Starting DbmlViewer script execution...');
try {
${dbmlViewerScript?no_esc}
console.log('DbmlViewer script executed successfully');
console.log('window.DbmlViewer after script:', typeof window.DbmlViewer);
if (typeof window.DbmlViewer === 'undefined') {
    console.error('ERROR: window.DbmlViewer is still undefined after script execution!');
}
} catch (e) {
console.error('Error executing DbmlViewer script:', e);
console.error('Error stack:', e.stack);
}
console.log('DbmlViewer script block finished');
    </script>
    <#else>
    <script>
    console.error('ERROR: dbmlViewerScript is not defined in template!');
    </script>
    </#if>
    
    <script>
        // DBML content - read from script tag to avoid escaping issues
        console.log('Initialization script starting, window.DbmlViewer:', typeof window.DbmlViewer);
        const dbmlContentRawEl = document.getElementById('dbml-content-raw');
        if (!dbmlContentRawEl) {
            console.error('dbml-content-raw element not found');
        }
        
        let dbmlContentRaw = dbmlContentRawEl ? dbmlContentRawEl.textContent : '';
        console.log('Raw DBML content length:', dbmlContentRaw.length);
        
        // Decode HTML entities to normal characters (&quot; -> ", &amp; -> &, etc.)
        function decodeHtmlEntities(text) {
            const textarea = document.createElement('textarea');
            textarea.innerHTML = text;
            return textarea.value;
        }
        
        const dbmlContent = decodeHtmlEntities(dbmlContentRaw);
        console.log('Decoded DBML content length:', dbmlContent.length);
        
        // Initialize DBML diagram with custom viewer
        let dbmlViewer = null;
        
        function initDbmlDiagram() {
            const diagramEl = document.getElementById('dbml-diagram');
            const codeEl = document.getElementById('dbml-code');
            
            if (!codeEl) {
                console.error('dbml-code element not found');
                return;
            }
            
            const preEl = codeEl.querySelector('pre');
            if (!preEl) {
                console.error('pre element not found in dbml-code');
                return;
            }
            
            // Show DBML code
            console.log('Setting DBML code, length:', dbmlContent.length);
            preEl.textContent = dbmlContent;
            
            try {
                // Debug: check if DbmlViewer is available
                console.log('Checking DbmlViewer availability...');
                console.log('typeof DbmlViewer:', typeof DbmlViewer);
                console.log('window.DbmlViewer:', window.DbmlViewer);
                
                if (typeof DbmlViewer === 'undefined' && typeof window.DbmlViewer === 'undefined') {
                    throw new Error('DbmlViewer library not loaded. Check console for details.');
                }
                
                // Use window.DbmlViewer if DbmlViewer is not directly available
                const ViewerClass = typeof DbmlViewer !== 'undefined' ? DbmlViewer : window.DbmlViewer;
                
                // Remove loading class and text - viewer will handle it
                diagramEl.classList.remove('loading');
                
                // Initialize viewer
                dbmlViewer = new ViewerClass('dbml-diagram', dbmlContent);
                
                // Setup reset view button
                const resetBtn = document.getElementById('reset-view-btn');
                if (resetBtn) {
                    resetBtn.addEventListener('click', () => {
                        if (dbmlViewer) {
                            dbmlViewer.resetView();
                        }
                    });
                }
                
            } catch (error) {
                console.error('DBML diagram error:', error);
                diagramEl.className = 'error';
                diagramEl.innerHTML = '<div style="padding: 40px; text-align: center; color: #c33;"><strong>Error rendering DBML diagram:</strong><br>' + 
                    error.message + 
                    '<br><br>You can view the DBML code in the "DBML Code" tab and copy it to <a href="https://dbdiagram.io" target="_blank">dbdiagram.io</a> for visualization.</div>';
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
                    // Pause rendering when code tab is active
                    if (dbmlViewer && dbmlViewer.animationFrame) {
                        cancelAnimationFrame(dbmlViewer.animationFrame);
                    }
                } else {
                    document.getElementById('dbml-code').classList.remove('active');
                    document.getElementById('dbml-diagram').style.display = 'block';
                    copyButton.classList.remove('active');
                    // Resume rendering when diagram tab is active
                    if (dbmlViewer) {
                        dbmlViewer.render();
                    }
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
        
        // Initialize diagram when DOM is ready
        function initializeWhenReady() {
            console.log('initializeWhenReady called');
            console.log('window.DbmlViewer:', typeof window.DbmlViewer);
            console.log('DbmlViewer:', typeof DbmlViewer);
            
            // Check if DbmlViewer is available
            if (typeof window.DbmlViewer !== 'undefined' || typeof DbmlViewer !== 'undefined') {
                console.log('DbmlViewer found, initializing...');
                initDbmlDiagram();
            } else {
                console.log('DbmlViewer not found, retrying...');
                // Wait a bit more if not ready yet, but limit retries
                const retryCount = window.dbmlInitRetryCount || 0;
                if (retryCount < 50) { // Max 5 seconds
                    window.dbmlInitRetryCount = retryCount + 1;
                    setTimeout(initializeWhenReady, 100);
                } else {
                    console.error('DbmlViewer failed to load after multiple retries');
                    const diagramEl = document.getElementById('dbml-diagram');
                    if (diagramEl) {
                        diagramEl.className = 'error';
                        diagramEl.innerHTML = '<div style="padding: 40px; text-align: center; color: #c33;"><strong>Error:</strong> DbmlViewer library failed to load.<br>Please check the browser console for details.</div>';
                    }
                }
            }
        }
        
        // Initialize immediately if DOM is ready, otherwise wait
        if (document.readyState === 'loading') {
            document.addEventListener('DOMContentLoaded', () => {
                console.log('DOMContentLoaded fired');
                initializeWhenReady();
            });
        } else {
            // DOM already loaded
            console.log('DOM already loaded, initializing immediately');
            initializeWhenReady();
        }
        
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