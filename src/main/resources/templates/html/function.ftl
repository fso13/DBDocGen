<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Function: ${function.name} - ${schema.name}</title>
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
        
        code {
            background: #f8f9fa;
            padding: 2px 6px;
            border-radius: 3px;
            font-family: 'Courier New', monospace;
            font-size: 0.9em;
        }
        
        pre {
            background: #f8f9fa;
            padding: 15px;
            border-radius: 4px;
            overflow-x: auto;
            border: 1px solid #ddd;
        }
        
        pre code {
            background: none;
            padding: 0;
        }
        
        .badge {
            display: inline-block;
            padding: 4px 8px;
            border-radius: 4px;
            font-size: 0.85em;
            font-weight: 500;
            margin-left: 8px;
        }
        
        .badge-primary {
            background: #667eea;
            color: white;
        }
        
        .badge-success {
            background: #28a745;
            color: white;
        }
        
        .badge-warning {
            background: #ffc107;
            color: #333;
        }
        
        .badge-info {
            background: #17a2b8;
            color: white;
        }
        
        a {
            color: #667eea;
            text-decoration: none;
        }
        
        a:hover {
            text-decoration: underline;
        }
        
        .signature {
            font-family: 'Courier New', monospace;
            font-size: 1.1em;
            padding: 15px;
            background: #f8f9fa;
            border-radius: 4px;
            border-left: 4px solid #667eea;
            margin-bottom: 20px;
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
        
        body.dark-theme .info-item {
            background: #3a3a3a;
        }
        
        body.dark-theme .signature {
            background: #3a3a3a;
            border-left-color: #667eea;
            color: #e0e0e0;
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
        
        body.dark-theme pre {
            background: #3a3a3a;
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
            <a href="../schema.html">${schema.name}</a> / 
            ${function.name}
        </div>
        
        <header>
            <h1>Function: ${function.name}</h1>
            <#if function.comment??>
                <div style="margin-top: 10px; opacity: 0.9;"><em>${function.comment}</em></div>
            </#if>
        </header>
        
        <div class="content">
            <div class="signature">
                <strong>${function.signature}</strong>
                <span class="badge badge-primary">→ ${function.returnType}</span>
            </div>
            
            <div class="info-grid">
                <div class="info-item">
                    <div class="info-label">Language</div>
                    <div class="info-value">${function.language}</div>
                </div>
                <div class="info-item">
                    <div class="info-label">Return Type</div>
                    <div class="info-value">${function.returnType}</div>
                </div>
                <#if function.parameters?has_content>
                    <div class="info-item">
                        <div class="info-label">Parameters</div>
                        <div class="info-value">${function.parameters?size}</div>
                    </div>
                </#if>
            </div>
            
            <#if function.isStrict || function.isVolatile || function.securityDefiner>
                <h2>Properties</h2>
                <div style="margin-bottom: 20px;">
                    <#if function.isStrict>
                        <span class="badge badge-warning">STRICT</span>
                    </#if>
                    <#if function.isVolatile>
                        <span class="badge badge-info">VOLATILE</span>
                    <#else>
                        <span class="badge badge-success">IMMUTABLE/STABLE</span>
                    </#if>
                    <#if function.securityDefiner>
                        <span class="badge badge-primary">SECURITY DEFINER</span>
                    </#if>
                </div>
            </#if>
            
            <#if function.parameters?has_content>
                <h2>Parameters</h2>
                <table>
                    <thead>
                        <tr>
                            <th>Name</th>
                            <th>Mode</th>
                            <th>Type</th>
                            <th>Default</th>
                        </tr>
                    </thead>
                    <tbody>
                        <#list function.parameters as param>
                            <tr>
                                <td><strong>${param.name!""}</strong></td>
                                <td>
                                    <#if param.mode??>
                                        <span class="badge badge-info">${param.mode}</span>
                                    <#else>
                                        <span class="badge badge-info">IN</span>
                                    </#if>
                                </td>
                                <td><code>${param.dataType}</code></td>
                                <td>${param.defaultValue!""}</td>
                            </tr>
                        </#list>
                    </tbody>
                </table>
            </#if>
            
            <#if function.body?? && function.body?has_content>
                <h2>Function Body</h2>
                <pre><code>${function.body}</code></pre>
            </#if>
        </div>
    </div>
    
    <script src="../../../js/app.js"></script>
</body>
</html>
