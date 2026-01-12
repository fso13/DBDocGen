<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Schema: ${schema.name} - ${database.databaseName}</title>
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
        
        .breadcrumb {
            margin-bottom: 20px;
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
            padding: 30px 20px;
            margin-bottom: 30px;
            border-radius: 8px;
            box-shadow: 0 4px 6px rgba(0,0,0,0.1);
        }
        
        h1 {
            font-size: 2em;
            margin-bottom: 10px;
        }
        
        .content {
            background: white;
            padding: 30px;
            border-radius: 8px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
            margin-bottom: 20px;
        }
        
        .tables-grid {
            display: grid;
            grid-template-columns: repeat(auto-fill, minmax(300px, 1fr));
            gap: 20px;
            margin-top: 20px;
        }
        
        .table-card {
            padding: 20px;
            background: #f8f9fa;
            border-left: 4px solid #667eea;
            border-radius: 4px;
            transition: transform 0.2s;
        }
        
        .table-card:hover {
            transform: translateX(5px);
            background: #e9ecef;
        }
        
        .table-card a {
            text-decoration: none;
            color: #333;
            font-weight: 500;
            font-size: 1.1em;
        }
        
        .table-card a:hover {
            color: #667eea;
        }
        
        .table-meta {
            margin-top: 8px;
            font-size: 0.9em;
            color: #666;
        }
        
        table {
            width: 100%;
            border-collapse: collapse;
            margin-top: 20px;
        }
        
        th, td {
            padding: 12px;
            text-align: left;
            border-bottom: 1px solid #ddd;
        }
        
        th {
            background: #f8f9fa;
            font-weight: 600;
            color: #333;
        }
        
        tr:hover {
            background: #f8f9fa;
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
        
        body.dark-theme .content {
            background: #2d2d2d;
            color: #e0e0e0;
        }
        
        body.dark-theme header {
            background: linear-gradient(135deg, #4a5568 0%, #5a3d7a 100%);
        }
        
        body.dark-theme .table-card {
            background: #3a3a3a;
        }
        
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
        <div class="breadcrumb">
            <a href="../../index.html">Home</a> / <a href="schema.html">Schema: ${schema.name}</a>
        </div>
        
        <header>
            <h1>Schema: ${schema.name}</h1>
            <#if schema.owner??>
                <div style="margin-top: 10px; opacity: 0.9;">Owner: ${schema.owner}</div>
            </#if>
            <#if schema.comment??>
                <div style="margin-top: 10px; opacity: 0.9;"><em>${schema.comment}</em></div>
            </#if>
        </header>
        
        <#if mermaidDiagram?? && mermaidDiagram?has_content>
            <div class="content">
                <h2>Database Diagrams</h2>
                <p style="margin-bottom: 15px; display: flex; gap: 10px; flex-wrap: wrap;">
                    <a href="er-diagram.html" style="display: inline-block; padding: 10px 20px; background: #667eea; color: white; text-decoration: none; border-radius: 4px; font-weight: 500;">
                        View ER Diagram (Mermaid) →
                    </a>
                    <a href="dbml-diagram.html" style="display: inline-block; padding: 10px 20px; background: #764ba2; color: white; text-decoration: none; border-radius: 4px; font-weight: 500;">
                        View DBML Diagram →
                    </a>
                </p>
            </div>
        </#if>
        
        <#if tables?has_content>
            <div class="content">
                <h2>Tables (${tables?size})</h2>
                <div class="tables-grid">
                    <#list tables as table>
                        <div class="table-card">
                            <a href="tables/${table.name}.html">${table.name}</a>
                            <div class="table-meta">
                                ${table.columns?size} columns
                                <#if options.includeRowCounts && table.rowCount??>
                                    • ${table.rowCount} rows
                                </#if>
                                <#if options.includeSizes && table.totalSize??>
                                    • ${(table.totalSize / 1024 / 1024)?string("0.##")} MB
                                </#if>
                                <#if table.comment??>
                                    <br><em>${table.comment}</em>
                                </#if>
                            </div>
                        </div>
                    </#list>
                </div>
            </div>
        </#if>
        
        <#if schema.views?has_content && options.includeViews>
            <div class="content">
                <h2>Views (${schema.views?size})</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Name</th>
                            <th>Type</th>
                            <th>Columns</th>
                            <th>Comment</th>
                        </tr>
                    </thead>
                    <tbody>
                        <#list schema.views as view>
                            <tr>
                                <td><a href="views/${view.name}.html">${view.name}</a></td>
                                <td><#if view.materialized>Materialized View<#else>View</#if></td>
                                <td>${view.columns?size}</td>
                                <td>${view.comment!""}</td>
                            </tr>
                        </#list>
                    </tbody>
                </table>
            </div>
        </#if>
        
        <#if schema.functions?has_content && options.includeFunctions>
            <div class="content">
                <h2>Functions (${schema.functions?size})</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Name</th>
                            <th>Return Type</th>
                            <th>Language</th>
                        </tr>
                    </thead>
                    <tbody>
                        <#list schema.functions as function>
                            <tr>
                                <td><a href="functions/${function.name}.html">${function.name}</a></td>
                                <td>${function.returnType}</td>
                                <td>${function.language}</td>
                            </tr>
                        </#list>
                    </tbody>
                </table>
            </div>
        </#if>
    </div>
    
    <script src="../js/app.js"></script>
</body>
</html>

