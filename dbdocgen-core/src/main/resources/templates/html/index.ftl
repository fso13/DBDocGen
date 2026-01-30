<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>${database.databaseName} - Database Documentation</title>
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
        }
        
        .container {
            max-width: 1200px;
            margin: 0 auto;
            padding: 20px;
        }
        
        header {
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            color: white;
            padding: 40px 20px;
            margin-bottom: 30px;
            border-radius: 8px;
            box-shadow: 0 4px 6px rgba(0,0,0,0.1);
        }
        
        h1 {
            font-size: 2.5em;
            margin-bottom: 10px;
        }
        
        .subtitle {
            font-size: 1.2em;
            opacity: 0.9;
        }
        
        .info-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
            gap: 20px;
            margin-bottom: 30px;
        }
        
        .info-card {
            background: white;
            padding: 20px;
            border-radius: 8px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }
        
        .info-card h3 {
            color: #667eea;
            margin-bottom: 10px;
        }
        
        .schemas-list {
            background: white;
            padding: 30px;
            border-radius: 8px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }
        
        .schemas-list h2 {
            margin-bottom: 20px;
            color: #333;
        }
        
        .schema-item {
            padding: 15px;
            margin-bottom: 10px;
            background: #f8f9fa;
            border-left: 4px solid #667eea;
            border-radius: 4px;
            transition: transform 0.2s;
        }
        
        .schema-item:hover {
            transform: translateX(5px);
            background: #e9ecef;
        }
        
        .schema-item a {
            text-decoration: none;
            color: #333;
            font-weight: 500;
            font-size: 1.1em;
        }
        
        .schema-item a:hover {
            color: #667eea;
        }
        
        .schema-meta {
            margin-top: 8px;
            font-size: 0.9em;
            color: #666;
        }
        
        footer {
            text-align: center;
            padding: 20px;
            color: #666;
            margin-top: 40px;
        }
        
        /* Search bar */
        .search-container {
            position: relative;
            margin-bottom: 20px;
        }
        
        .search-wrapper {
            position: relative;
            max-width: 600px;
            margin: 0 auto 20px;
        }
        
        #search-input {
            width: 100%;
            padding: 12px 40px 12px 16px;
            border: 2px solid #ddd;
            border-radius: 8px;
            font-size: 16px;
            transition: all 0.3s;
        }
        
        #search-input:focus {
            outline: none;
            border-color: #667eea;
            box-shadow: 0 0 0 3px rgba(102, 126, 234, 0.1);
        }
        
        .search-shortcut {
            position: absolute;
            right: 12px;
            top: 50%;
            transform: translateY(-50%);
            background: #f8f9fa;
            border: 1px solid #ddd;
            border-radius: 4px;
            padding: 2px 6px;
            font-size: 12px;
            color: #666;
        }
        
        #search-overlay {
            position: fixed;
            top: 0;
            left: 0;
            right: 0;
            bottom: 0;
            background: rgba(0, 0, 0, 0.3);
            z-index: 998;
            display: none;
        }
        
        #search-results {
            position: absolute;
            top: 100%;
            left: 0;
            right: 0;
            background: white;
            border: 1px solid #ddd;
            border-radius: 8px;
            box-shadow: 0 4px 12px rgba(0,0,0,0.15);
            max-height: 400px;
            overflow-y: auto;
            z-index: 999;
            display: none;
            margin-top: 4px;
        }
        
        .search-result-item {
            display: block;
            padding: 12px 16px;
            border-bottom: 1px solid #f0f0f0;
            text-decoration: none;
            color: #333;
            transition: background 0.2s;
        }
        
        .search-result-item:hover {
            background: #f8f9fa;
        }
        
        .search-result-item:last-child {
            border-bottom: none;
        }
        
        .search-result-title {
            font-weight: 500;
            margin-bottom: 4px;
        }
        
        .search-result-type {
            font-size: 12px;
            color: #666;
            text-transform: capitalize;
        }
        
        .search-result-item mark {
            background: #fff3cd;
            padding: 0 2px;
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
        
        body.dark-theme .info-card,
        body.dark-theme .schemas-list,
        body.dark-theme .content {
            background: #2d2d2d;
            color: #e0e0e0;
        }
        
        body.dark-theme header {
            background: linear-gradient(135deg, #4a5568 0%, #5a3d7a 100%);
        }
        
        body.dark-theme .schema-item,
        body.dark-theme .table-card {
            background: #3a3a3a;
        }
        
        body.dark-theme .schema-item:hover,
        body.dark-theme .table-card:hover {
            background: #4a4a4a;
        }
        
        body.dark-theme #search-input {
            background: #2d2d2d;
            border-color: #4a4a4a;
            color: #e0e0e0;
        }
        
        body.dark-theme #search-results {
            background: #2d2d2d;
            border-color: #4a4a4a;
        }
        
        body.dark-theme .search-result-item {
            color: #e0e0e0;
            border-bottom-color: #4a4a4a;
        }
        
        body.dark-theme .search-result-item:hover {
            background: #3a3a3a;
        }
        
        body.dark-theme #theme-toggle {
            background: #2d2d2d;
            border-color: #4a4a4a;
            color: #e0e0e0;
        }
        
        body.dark-theme th {
            background: #3a3a3a;
            color: #e0e0e0;
        }
        
        body.dark-theme tr:hover {
            background: #3a3a3a;
        }
        
        body.dark-theme code {
            background: #3a3a3a;
            color: #e0e0e0;
        }
        
        body.dark-theme footer {
            color: #999;
        }
    </style>
</head>
<body class="light-theme">
    <div class="theme-toggle-container">
        <button id="theme-toggle" title="Switch to dark theme">🌙</button>
    </div>
    
    <div class="container">
        <div class="search-wrapper">
            <div class="search-container">
                <input type="text" id="search-input" placeholder="Search documentation (Ctrl+K)" autocomplete="off">
                <div class="search-shortcut">Ctrl+K</div>
                <div id="search-overlay"></div>
                <div id="search-results"></div>
            </div>
        </div>
        
        <header>
            <h1>${database.databaseName}</h1>
            <div class="subtitle">Database Documentation</div>
            <#if database.serverVersion??>
                <div class="subtitle" style="margin-top: 10px; font-size: 0.9em;">
                    PostgreSQL ${database.serverVersion}
                </div>
            </#if>
        </header>
        
        <div class="info-grid">
            <div class="info-card">
                <h3>Schemas</h3>
                <p style="font-size: 2em; font-weight: bold; color: #667eea;">${schemas?size}</p>
            </div>
            <div class="info-card">
                <h3>Total Tables</h3>
                <p style="font-size: 2em; font-weight: bold; color: #667eea;">
                    <#assign totalTables = 0>
                    <#list schemas as schema>
                        <#assign totalTables = totalTables + schema.tables?size>
                    </#list>
                    ${totalTables}
                </p>
            </div>
            <div class="info-card">
                <h3>Generated</h3>
                <p style="font-size: 1.2em; color: #666;">
                    ${analyzedAtFormatted}
                </p>
            </div>
        </div>
        
        <div class="schemas-list">
            <h2>Database Diagrams</h2>
            <div style="margin-bottom: 30px; padding: 20px; background: #f8f9fa; border-radius: 8px;">
                <p style="margin-bottom: 15px; display: flex; gap: 10px; flex-wrap: wrap;">
                    <a href="er-diagram.html" style="display: inline-block; padding: 10px 20px; background: #667eea; color: white; text-decoration: none; border-radius: 4px; font-weight: 500;">
                        View ER Diagram (Mermaid) →
                    </a>
                    <a href="dbml-diagram.html" style="display: inline-block; padding: 10px 20px; background: #764ba2; color: white; text-decoration: none; border-radius: 4px; font-weight: 500;">
                        View DBML Diagram →
                    </a>
                </p>
            </div>
        </div>
        
        <div class="schemas-list">
            <h2>Database Schemas</h2>
            <#list schemas as schema>
                <div class="schema-item">
                    <a href="schemas/${schema.name}/schema.html">${schema.name}</a>
                    <div class="schema-meta">
                        ${schema.tables?size} tables
                        <#if schema.views?has_content>
                            • ${schema.views?size} views
                        </#if>
                        <#if schema.functions?has_content>
                            • ${schema.functions?size} functions
                        </#if>
                        <#if schema.comment??>
                            <br><em>${schema.comment}</em>
                        </#if>
                        <#if schema.tables?size gt 0>
                            <br>
                            <a href="schemas/${schema.name}/er-diagram.html" style="color: #667eea; text-decoration: none; font-size: 0.9em; margin-right: 10px;">ER Diagram</a>
                            <a href="schemas/${schema.name}/dbml-diagram.html" style="color: #764ba2; text-decoration: none; font-size: 0.9em;">DBML Diagram</a>
                        </#if>
                    </div>
                </div>
            </#list>
        </div>
        
        <footer>
            <p>Generated by DBDocGen - Database Documentation Generator</p>
        </footer>
    </div>
    
    <script src="js/app.js"></script>
</body>
</html>

