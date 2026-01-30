# View: ${view.name}

<#if view.owner??>
**Owner:** ${view.owner}  
</#if>
<#if view.comment??>
**Description:** ${view.comment}
</#if>

[← Back to Schema](../${schema.name}.md)

## Overview

| Property | Value |
|----------|-------|
| Type | <#if view.materialized>Materialized View<#else>View</#if> |
| Columns | ${view.columns?size} |
<#if view.dependencies?has_content>
| Dependencies | ${view.dependencies?size} |
</#if>

<#if view.columns?has_content>
## Columns

| Name | Type | Nullable | Default | Comment |
|------|------|----------|---------|---------|
<#list view.columns as column>
| **${column.name}** | ${column.dataType} | <#if column.nullable>YES<#else>NO</#if> | ${column.defaultValue!""} | ${column.comment!""} |
</#list>
</#if>

<#if view.dependencies?has_content>
## Dependencies

| Name | Schema | Type |
|------|--------|------|
<#list view.dependencies as dep>
| ${dep.name} | ${dep.schema} | ${dep.type} |
</#list>
</#if>

## Definition

```sql
${view.definition}
```
