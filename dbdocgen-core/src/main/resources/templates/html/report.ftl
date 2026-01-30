<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>Database Report - ${databaseName}</title>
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
            max-width: 1400px;
            margin: 0 auto;
            padding: 20px;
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
            font-size: 2.2em;
            margin-bottom: 10px;
        }
        
        .subtitle {
            font-size: 1.1em;
            opacity: 0.9;
        }
        
        .section {
            background: white;
            padding: 25px;
            margin-bottom: 25px;
            border-radius: 8px;
            box-shadow: 0 2px 4px rgba(0,0,0,0.1);
        }
        
        .section-title {
            font-size: 1.8em;
            margin-bottom: 20px;
            color: #667eea;
            border-bottom: 2px solid #667eea;
            padding-bottom: 10px;
        }
        
        .stats-grid {
            display: grid;
            grid-template-columns: repeat(auto-fit, minmax(250px, 1fr));
            gap: 15px;
            margin-bottom: 20px;
        }
        
        .stat-card {
            background: #f8f9fa;
            padding: 15px;
            border-radius: 6px;
            border-left: 4px solid #667eea;
        }
        
        .stat-label {
            font-size: 0.9em;
            color: #666;
            margin-bottom: 5px;
        }
        
        .stat-value {
            font-size: 1.5em;
            font-weight: bold;
            color: #333;
        }
        
        /* Filter section */
        .filters {
            background: #f8f9fa;
            padding: 15px;
            border-radius: 6px;
            margin-bottom: 20px;
            display: flex;
            gap: 15px;
            flex-wrap: wrap;
            align-items: center;
        }
        
        .filter-group {
            display: flex;
            align-items: center;
            gap: 8px;
        }
        
        .filter-group label {
            font-weight: 600;
            color: #555;
        }
        
        .filter-group select {
            padding: 8px 12px;
            border: 1px solid #ddd;
            border-radius: 4px;
            font-size: 14px;
            background: white;
            cursor: pointer;
        }
        
        .filter-group select:focus {
            outline: none;
            border-color: #667eea;
        }
        
        /* Issues table */
        .issues-table {
            width: 100%;
            border-collapse: collapse;
            margin-top: 15px;
        }
        
        .issues-table th {
            background: #667eea;
            color: white;
            padding: 12px;
            text-align: left;
            font-weight: 600;
            position: sticky;
            top: 0;
        }
        
        .issues-table td {
            padding: 12px;
            border-bottom: 1px solid #e0e0e0;
        }
        
        .issues-table tr:hover {
            background: #f8f9fa;
        }
        
        .severity-error {
            color: #dc3545;
            font-weight: bold;
        }
        
        .severity-warning {
            color: #ff9800;
            font-weight: bold;
        }
        
        .severity-info {
            color: #2196f3;
            font-weight: bold;
        }
        
        .no-results {
            text-align: center;
            padding: 40px;
            color: #999;
            font-size: 1.1em;
        }
        
        /* Naming analysis */
        .score-display {
            text-align: center;
            padding: 30px;
            background: linear-gradient(135deg, #667eea 0%, #764ba2 100%);
            color: white;
            border-radius: 8px;
            margin-bottom: 20px;
        }
        
        .score-value {
            font-size: 3em;
            font-weight: bold;
            margin-bottom: 10px;
        }
        
        .score-label {
            font-size: 1.2em;
            opacity: 0.9;
        }
        
        .recommendations {
            background: #fff3cd;
            border-left: 4px solid #ffc107;
            padding: 15px;
            margin-top: 20px;
            border-radius: 4px;
        }
        
        .recommendations h3 {
            margin-bottom: 10px;
            color: #856404;
        }
        
        .recommendations ul {
            margin-left: 20px;
        }
        
        .recommendations li {
            margin-bottom: 8px;
        }
        
        table {
            width: 100%;
            border-collapse: collapse;
        }
        
        table th, table td {
            padding: 10px;
            text-align: left;
            border-bottom: 1px solid #e0e0e0;
        }
        
        table th {
            background: #f8f9fa;
            font-weight: 600;
            color: #555;
        }
        
        table tr:hover {
            background: #f8f9fa;
        }
    </style>
</head>
<body>
    <div class="container">
        <header>
            <h1>Database Report</h1>
            <div class="subtitle">${databaseName} - Generated on ${generationDate}</div>
        </header>
        
        <!-- Statistics Section -->
        <div class="section">
            <h2 class="section-title">Statistics</h2>
            
            <div class="stats-grid">
                <div class="stat-card">
                    <div class="stat-label">Total Schemas</div>
                    <div class="stat-value">${statistics.totalSchemas}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Total Tables</div>
                    <div class="stat-value">${statistics.totalTables}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Total Views</div>
                    <div class="stat-value">${statistics.totalViews}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Total Functions</div>
                    <div class="stat-value">${statistics.totalFunctions}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Total Indexes</div>
                    <div class="stat-value">${statistics.totalIndexes}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Total Constraints</div>
                    <div class="stat-value">${statistics.totalConstraints}</div>
                </div>
                <#if statistics.totalDatabaseSize??>
                <div class="stat-card">
                    <div class="stat-label">Total Database Size</div>
                    <div class="stat-value">${formatBytes(statistics.totalDatabaseSize)}</div>
                </div>
                </#if>
                <div class="stat-card">
                    <div class="stat-label">Tables without Primary Keys</div>
                    <div class="stat-value">${statistics.tablesWithoutPrimaryKeys}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Tables without Indexes</div>
                    <div class="stat-value">${statistics.tablesWithoutIndexes}</div>
                </div>
            </div>
        </div>
        
        <!-- Issues Section -->
        <div class="section">
            <h2 class="section-title">Issues</h2>
            
            <div class="filters">
                <div class="filter-group">
                    <label for="severityFilter">Severity:</label>
                    <select id="severityFilter">
                        <option value="all">All</option>
                        <option value="ERROR">Error</option>
                        <option value="WARNING">Warning</option>
                        <option value="INFO">Info</option>
                    </select>
                </div>
                <div class="filter-group">
                    <label for="categoryFilter">Category:</label>
                    <select id="categoryFilter">
                        <option value="all">All</option>
                        <#list categories as category>
                        <option value="${category}">${category}</option>
                        </#list>
                    </select>
                </div>
            </div>
            
            <div id="issuesContainer">
                <table class="issues-table">
                    <thead>
                        <tr>
                            <th>Severity</th>
                            <th>Category</th>
                            <th>Title</th>
                            <th>Affected Object</th>
                            <th>Description</th>
                            <th>Recommendation</th>
                        </tr>
                    </thead>
                    <tbody id="issuesTableBody">
                        <#list issues as issue>
                        <tr data-severity="${issue.severity}" data-category="${issue.category}">
                            <td class="severity-${issue.severity?lower_case}">${issue.severity}</td>
                            <td>${issue.category}</td>
                            <td>${issue.title}</td>
                            <td>${issue.affectedObject}</td>
                            <td>${issue.description}</td>
                            <td>${issue.recommendation}</td>
                        </tr>
                        </#list>
                    </tbody>
                </table>
                <div id="noResults" class="no-results" style="display: none;">
                    No issues match the selected filters.
                </div>
            </div>
        </div>
        
        <!-- Naming Analysis Section -->
        <div class="section">
            <h2 class="section-title">Naming Analysis</h2>
            
            <div class="score-display">
                <div class="score-value">${(namingAnalysis.overallScore * 100)?int}%</div>
                <div class="score-label">Overall Naming Consistency Score</div>
            </div>
            
            <div class="stats-grid">
                <div class="stat-card">
                    <div class="stat-label">Total Objects Analyzed</div>
                    <div class="stat-value">${namingAnalysis.totalObjectsAnalyzed}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Consistent Objects</div>
                    <div class="stat-value">${namingAnalysis.consistentObjects}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Inconsistent Objects</div>
                    <div class="stat-value">${namingAnalysis.inconsistentObjects}</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Table Naming Score</div>
                    <div class="stat-value">${(namingAnalysis.tableNamingScore * 100)?int}%</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Column Naming Score</div>
                    <div class="stat-value">${(namingAnalysis.columnNamingScore * 100)?int}%</div>
                </div>
                <div class="stat-card">
                    <div class="stat-label">Index Naming Score</div>
                    <div class="stat-value">${(namingAnalysis.indexNamingScore * 100)?int}%</div>
                </div>
            </div>
            
            <#if namingAnalysis.recommendations?size gt 0>
            <div class="recommendations">
                <h3>Recommendations</h3>
                <ul>
                    <#list namingAnalysis.recommendations as recommendation>
                    <li>${recommendation}</li>
                    </#list>
                </ul>
            </div>
            </#if>
            
            <#assign allNamingIssues = namingAnalysis.tableNamingIssues + namingAnalysis.columnNamingIssues + namingAnalysis.indexNamingIssues + namingAnalysis.constraintNamingIssues>
            <#if allNamingIssues?size gt 0>
            <h3 style="margin-top: 30px; margin-bottom: 15px;">Naming Issues</h3>
            <table>
                <thead>
                    <tr>
                        <th>Object Type</th>
                        <th>Object Name</th>
                        <th>Full Path</th>
                        <th>Issue</th>
                        <th>Suggestion</th>
                    </tr>
                </thead>
                <tbody>
                    <#list allNamingIssues as issue>
                    <tr>
                        <td>${issue.objectType}</td>
                        <td>${issue.objectName}</td>
                        <td>${issue.fullPath}</td>
                        <td>${issue.issue}</td>
                        <td>${issue.suggestion!""}</td>
                    </tr>
                    </#list>
                </tbody>
            </table>
            </#if>
        </div>
        
        <!-- Schema Statistics Section -->
        <#if statistics.schemaStatistics?size gt 0>
        <div class="section">
            <h2 class="section-title">Schema Statistics</h2>
            <table>
                <thead>
                    <tr>
                        <th>Schema</th>
                        <th>Tables</th>
                        <th>Views</th>
                        <th>Functions</th>
                        <th>Sequences</th>
                        <th>Size</th>
                        <th>Tables with Comments</th>
                        <th>Tables without PK</th>
                    </tr>
                </thead>
                <tbody>
                    <#list statistics.schemaStatistics as schemaStat>
                    <tr>
                        <td>${schemaStat.schemaName}</td>
                        <td>${schemaStat.tablesCount}</td>
                        <td>${schemaStat.viewsCount}</td>
                        <td>${schemaStat.functionsCount}</td>
                        <td>${schemaStat.sequencesCount}</td>
                        <td><#if schemaStat.totalSize??>${formatBytes(schemaStat.totalSize)}<#else>N/A</#if></td>
                        <td>${schemaStat.tablesWithComments}</td>
                        <td>${schemaStat.tablesWithoutPrimaryKeys}</td>
                    </tr>
                    </#list>
                </tbody>
            </table>
        </div>
        </#if>
    </div>
    
    <script>
        // Filter functionality
        const severityFilter = document.getElementById('severityFilter');
        const categoryFilter = document.getElementById('categoryFilter');
        const issuesTableBody = document.getElementById('issuesTableBody');
        const noResults = document.getElementById('noResults');
        
        function filterIssues() {
            const selectedSeverity = severityFilter.value;
            const selectedCategory = categoryFilter.value;
            
            const rows = issuesTableBody.querySelectorAll('tr');
            let visibleCount = 0;
            
            rows.forEach(row => {
                const rowSeverity = row.getAttribute('data-severity');
                const rowCategory = row.getAttribute('data-category');
                
                const severityMatch = selectedSeverity === 'all' || rowSeverity === selectedSeverity;
                const categoryMatch = selectedCategory === 'all' || rowCategory === selectedCategory;
                
                if (severityMatch && categoryMatch) {
                    row.style.display = '';
                    visibleCount++;
                } else {
                    row.style.display = 'none';
                }
            });
            
            // Show/hide "no results" message
            if (visibleCount === 0) {
                noResults.style.display = 'block';
                issuesTableBody.parentElement.style.display = 'none';
            } else {
                noResults.style.display = 'none';
                issuesTableBody.parentElement.style.display = '';
            }
        }
        
        severityFilter.addEventListener('change', filterIssues);
        categoryFilter.addEventListener('change', filterIssues);
        
        // Initial filter
        filterIssues();
    </script>
</body>
</html>
