# Schema: ${schema.name}

<#if schema.owner??>
**Owner:** ${schema.owner}  
</#if>
<#if schema.comment??>
**Description:** ${schema.comment}
</#if>

[← Back to Overview](../README.md)

## ER Diagram

<#if generateErDiagram??>
${generateErDiagram(schema)}
</#if>

## Tables

<#if tables?has_content>
| Table Name | Columns | <#if options.includeRowCounts>Rows</#if> | <#if options.includeSizes>Size</#if> | Description |
|------------|---------|<#if options.includeRowCounts>------|</#if><#if options.includeSizes>------|</#if>-----------|
<#list tables as table>
| [${table.name}](tables/${table.name}.md) | ${table.columns?size} | <#if options.includeRowCounts && table.rowCount??>${table.rowCount}</#if> | <#if options.includeSizes && table.totalSize??>${(table.totalSize / 1024 / 1024)?string("0.##")} MB</#if> | ${table.comment!""} |
</#list>
</#if>

<#if schema.views?has_content && options.includeViews>
## Views

| View Name | Type | Columns | Description |
|-----------|------|---------|-------------|
<#list schema.views as view>
| [${view.name}](views/${view.name}.md) | <#if view.materialized>Materialized View<#else>View</#if> | ${view.columns?size} | ${view.comment!""} |
</#list>
</#if>

<#if schema.functions?has_content && options.includeFunctions>
## Functions

| Function Name | Return Type | Language |
|---------------|-------------|----------|
<#list schema.functions as function>
| ${function.name} | ${function.returnType} | ${function.language} |
</#list>
</#if>

