# Table: ${table.name}

<#if table.owner??>
**Owner:** ${table.owner}  
</#if>
<#if table.comment??>
**Description:** ${table.comment}
</#if>

[← Back to Schema](../${schema.name}.md)

## ER Diagram

<#if generateErDiagram??>
${generateErDiagram(table, schema)}
</#if>

## Overview

| Property | Value |
|----------|-------|
| Columns | ${table.columns?size} |
<#if options.includeRowCounts && table.rowCount??>
| Rows | ${table.rowCount} |
</#if>
<#if options.includeSizes && table.totalSize??>
| Size | ${(table.totalSize / 1024 / 1024)?string("0.##")} MB |
</#if>
<#if table.indexes?has_content>
| Indexes | ${table.indexes?size} |
</#if>
<#if table.constraints?has_content>
| Constraints | ${table.constraints?size} |
</#if>

## Columns

| Name | Type | Nullable | Default | Comment |
|------|------|----------|---------|---------|
<#list table.columns as column>
| **${column.name}** | ${column.dataType} | <#if column.nullable>YES<#else>NO</#if> | ${column.defaultValue!""} | ${column.comment!""} |
</#list>

<#if table.indexes?has_content && options.includeIndexes>
## Indexes

| Name | Type | Unique | Columns |
|------|------|--------|---------|
<#list table.indexes as index>
| ${index.name} | ${index.indexType} | <#if index.unique>Yes<#else>No</#if> | ${index.columns?map(c -> c.columnName)?join(", ")} |
</#list>
</#if>

<#assign foreignKeys = table.constraints?filter(c -> c.type == "FOREIGN_KEY")>
<#if foreignKeys?has_content && options.includeConstraints>
## Foreign Keys

| Name | Columns | References | Referenced Columns | Actions |
|------|---------|------------|-------------------|---------|
<#list foreignKeys as fk>
| **${fk.name}** | ${fk.columns?join(", ")} | ${fk.referencedSchema}.${fk.referencedTable} | ${fk.referencedColumns?join(", ")} | <#if fk.onDelete??>ON DELETE ${fk.onDelete}<#if fk.onUpdate??><br>ON UPDATE ${fk.onUpdate}</#if><#elseif fk.onUpdate??>ON UPDATE ${fk.onUpdate}</#if> |
</#list>
</#if>

<#assign primaryKeys = table.constraints?filter(c -> c.type == "PRIMARY_KEY")>
<#assign uniqueConstraints = table.constraints?filter(c -> c.type == "UNIQUE")>
<#assign checkConstraints = table.constraints?filter(c -> c.type == "CHECK")>
<#if (primaryKeys?has_content || uniqueConstraints?has_content || checkConstraints?has_content) && options.includeConstraints>
## Other Constraints

| Name | Type | Details |
|------|------|---------|
<#list primaryKeys as constraint>
| ${constraint.name} | **PRIMARY KEY** | Columns: ${constraint.columns?join(", ")} |
</#list>
<#list uniqueConstraints as constraint>
| ${constraint.name} | **UNIQUE** | Columns: ${constraint.columns?join(", ")} |
</#list>
<#list checkConstraints as constraint>
| ${constraint.name} | **CHECK** | `${constraint.condition}` |
</#list>
</#if>

