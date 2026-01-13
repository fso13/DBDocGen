<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Table: ${table.name} - ${schema.name}</title>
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
        
        .info-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(200px, 1fr));
            gap: 15px;
            margin-bottom: 20px;
        }
        
        .info-item {
            padding: 15px;
            background: #f8f9fa;
            border-radius: 4px;
        }
        
        .info-label {
            font-size: 0.9em;
            color: #666;
            margin-bottom: 5px;
        }
        
        .info-value {
            font-size: 1.2em;
            font-weight: 600;
            color: #333;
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
        
        .nullable {
            color: #28a745;
        }
        
        .not-nullable {
            color: #dc3545;
        }
        
        .pk {
            background: #fff3cd;
            font-weight: 600;
        }
        
        .fk {
            background: #d1ecf1;
        }
        
        code {
            background: #f8f9fa;
            padding: 2px 6px;
            border-radius: 3px;
            font-family: 'Courier New', monospace;
            font-size: 0.9em;
        }
        
        a {
            color: #667eea;
            text-decoration: none;
        }
        
        a:hover {
            text-decoration: underline;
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
            <a href="../../../index.html">Home</a> / 
            <a href="../schema.html" target="_self">${schema.name}</a> / 
            ${table.name}
        </div>
        
        <header>
            <h1>Table: ${table.name}</h1>
            <#if table.owner??>
                <div style="margin-top: 10px; opacity: 0.9;">Owner: ${table.owner}</div>
            </#if>
            <#if table.comment??>
                <div style="margin-top: 10px; opacity: 0.9;"><em>${table.comment}</em></div>
            </#if>
        </header>
        
        <#if mermaidDiagram?? && mermaidDiagram?has_content>
            <div class="content">
                <h2>Database Diagrams</h2>
                <p style="margin-bottom: 15px; display: flex; gap: 10px; flex-wrap: wrap;">
                    <a href="${table.name}-er-diagram.html" style="display: inline-block; padding: 10px 20px; background: #667eea; color: white; text-decoration: none; border-radius: 4px; font-weight: 500;">
                        View ER Diagram (Mermaid) →
                    </a>
                    <a href="${table.name}-dbml-diagram.html" style="display: inline-block; padding: 10px 20px; background: #764ba2; color: white; text-decoration: none; border-radius: 4px; font-weight: 500;">
                        View DBML Diagram →
                    </a>
                </p>
            </div>
        </#if>
        
        <div class="content">
            <div class="info-grid">
                <div class="info-item">
                    <div class="info-label">Columns</div>
                    <div class="info-value">${table.columns?size}</div>
                </div>
                <#if options.includeRowCounts && table.rowCount??>
                    <div class="info-item">
                        <div class="info-label">Rows</div>
                        <div class="info-value">${table.rowCount}</div>
                    </div>
                </#if>
                <#if options.includeSizes && table.totalSize??>
                    <div class="info-item">
                        <div class="info-label">Size</div>
                        <div class="info-value">${(table.totalSize / 1024 / 1024)?string("0.##")} MB</div>
                    </div>
                </#if>
                <#if table.indexes?has_content>
                    <div class="info-item">
                        <div class="info-label">Indexes</div>
                        <div class="info-value">${table.indexes?size}</div>
                    </div>
                </#if>
                <#if table.constraints?has_content>
                    <div class="info-item">
                        <div class="info-label">Constraints</div>
                        <div class="info-value">${table.constraints?size}</div>
                    </div>
                </#if>
            </div>
            
            <h2>Columns</h2>
            <table>
                <thead>
                    <tr>
                        <th>Name</th>
                        <th>Type</th>
                        <th>Nullable</th>
                        <th>Default</th>
                        <th>Comment</th>
                    </tr>
                </thead>
                <tbody>
                    <#list table.columns as column>
                        <tr class="<#if table.constraints?filter(c -> c.type == "PRIMARY_KEY" && c.columns?seq_contains(column.name))?has_content>pk</#if>">
                            <td><strong>${column.name}</strong></td>
                            <td>${column.dataType}</td>
                            <td class="<#if column.nullable>nullable<#else>not-nullable</#if>">
                                <#if column.nullable>YES<#else>NO</#if>
                            </td>
                            <td>${column.defaultValue!""}</td>
                            <td>${column.comment!""}</td>
                        </tr>
                    </#list>
                </tbody>
            </table>
        </div>
        
        <#if table.indexes?has_content && options.includeIndexes>
            <div class="content">
                <h2>Indexes (${table.indexes?size})</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Name</th>
                            <th>Type</th>
                            <th>Unique</th>
                            <th>Columns</th>
                        </tr>
                    </thead>
                    <tbody>
                        <#list table.indexes as index>
                            <tr>
                                <td>${index.name}</td>
                                <td>${index.indexType}</td>
                                <td><#if index.unique>Yes<#else>No</#if></td>
                                <td>${index.columns?map(c -> c.columnName)?join(", ")}</td>
                            </tr>
                        </#list>
                    </tbody>
                </table>
            </div>
        </#if>
        
        <#assign foreignKeys = table.constraints?filter(c -> c.type == "FOREIGN_KEY")>
        <#if foreignKeys?has_content && options.includeConstraints>
            <div class="content">
                <h2>Foreign Keys (${foreignKeys?size})</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Name</th>
                            <th>Columns</th>
                            <th>References</th>
                            <th>Referenced Columns</th>
                            <#assign hasActions = false>
                            <#list foreignKeys as fk>
                                <#if fk.onDelete?? || fk.onUpdate??>
                                    <#assign hasActions = true>
                                    <#break>
                                </#if>
                            </#list>
                            <#if hasActions>
                                <th>Actions</th>
                            </#if>
                        </tr>
                    </thead>
                    <tbody>
                        <#list foreignKeys as fk>
                            <tr>
                                <td><strong>${fk.name}</strong></td>
                                <td>${fk.columns?join(", ")}</td>
                                <td>
                                    <#if fk.referencedSchema == schema.name>
                                        <a href="./${fk.referencedTable}.html" style="color: #667eea; text-decoration: none; font-weight: 500;">
                                            ${fk.referencedTable}
                                        </a>
                                    <#else>
                                        <a href="../../${fk.referencedSchema}/tables/${fk.referencedTable}.html" style="color: #667eea; text-decoration: none; font-weight: 500;">
                                            ${fk.referencedSchema}.${fk.referencedTable}
                                        </a>
                                    </#if>
                                </td>
                                <td>${fk.referencedColumns?join(", ")}</td>
                                <#if hasActions>
                                    <td>
                                        <#if fk.onDelete??>ON DELETE ${fk.onDelete}<#if fk.onUpdate??><br></#if></#if>
                                        <#if fk.onUpdate??>ON UPDATE ${fk.onUpdate}</#if>
                                    </td>
                                </#if>
                            </tr>
                        </#list>
                    </tbody>
                </table>
            </div>
        </#if>
        
        <#assign primaryKeys = table.constraints?filter(c -> c.type == "PRIMARY_KEY")>
        <#assign uniqueConstraints = table.constraints?filter(c -> c.type == "UNIQUE")>
        <#assign checkConstraints = table.constraints?filter(c -> c.type == "CHECK")>
        <#if (primaryKeys?has_content || uniqueConstraints?has_content || checkConstraints?has_content) && options.includeConstraints>
            <div class="content">
                <h2>Other Constraints</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Name</th>
                            <th>Type</th>
                            <th>Details</th>
                        </tr>
                    </thead>
                    <tbody>
                        <#list primaryKeys as constraint>
                            <tr>
                                <td>${constraint.name}</td>
                                <td><strong>PRIMARY KEY</strong></td>
                                <td>Columns: ${constraint.columns?join(", ")}</td>
                            </tr>
                        </#list>
                        <#list uniqueConstraints as constraint>
                            <tr>
                                <td>${constraint.name}</td>
                                <td><strong>UNIQUE</strong></td>
                                <td>Columns: ${constraint.columns?join(", ")}</td>
                            </tr>
                        </#list>
                        <#list checkConstraints as constraint>
                            <tr>
                                <td>${constraint.name}</td>
                                <td><strong>CHECK</strong></td>
                                <td><code>${constraint.condition}</code></td>
                            </tr>
                        </#list>
                    </tbody>
                </table>
            </div>
        </#if>
    </div>
    
    <script src="../../../js/app.js"></script>
</body>
</html>

