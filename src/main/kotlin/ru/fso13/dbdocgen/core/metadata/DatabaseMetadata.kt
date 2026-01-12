package ru.fso13.dbdocgen.core.metadata

import java.time.LocalDateTime

/**
 * Root metadata object representing a complete database structure
 */
data class DatabaseMetadata(
    val databaseName: String,
    val serverVersion: String? = null,
    val schemas: List<Schema> = emptyList(),
    val roles: List<Role> = emptyList(),
    val extensions: List<Extension> = emptyList(),
    val analyzedAt: LocalDateTime = LocalDateTime.now()
)

/**
 * Database schema
 */
data class Schema(
    val name: String,
    val owner: String? = null,
    val comment: String? = null,
    val tables: List<Table> = emptyList(),
    val views: List<View> = emptyList(),
    val functions: List<Function> = emptyList(),
    val sequences: List<Sequence> = emptyList(),
    val enums: List<EnumType> = emptyList()
)

/**
 * Database table
 */
data class Table(
    val name: String,
    val schema: String,
    val owner: String? = null,
    val comment: String? = null,
    val rowCount: Long? = null,
    val totalSize: Long? = null, // in bytes
    val inheritedTables: List<String> = emptyList(), // PostgreSQL table inheritance
    val columns: List<Column> = emptyList(),
    val indexes: List<Index> = emptyList(),
    val constraints: List<Constraint> = emptyList(),
    val triggers: List<Trigger> = emptyList()
)

/**
 * Table column
 */
data class Column(
    val name: String,
    val tableName: String,
    val schema: String,
    val dataType: String,
    val isNullable: Boolean = true,
    val defaultValue: String? = null,
    val isUnique: Boolean = false,
    val comment: String? = null,
    val characterMaximumLength: Int? = null,
    val numericPrecision: Int? = null,
    val numericScale: Int? = null
) {
    // Helper properties for FreeMarker templates
    val nullable: Boolean get() = isNullable
    val unique: Boolean get() = isUnique
}

/**
 * Database index
 */
data class Index(
    val name: String,
    val tableName: String,
    val schema: String,
    val indexType: IndexType,
    val isUnique: Boolean = false,
    val columns: List<IndexColumn> = emptyList(),
    val condition: String? = null, // for partial indexes
    val comment: String? = null
) {
    // Helper property for FreeMarker templates
    val unique: Boolean get() = isUnique
}

/**
 * Index column with sort order
 */
data class IndexColumn(
    val columnName: String,
    val sortOrder: SortOrder = SortOrder.ASC,
    val nullsOrder: NullsOrder? = null
)

enum class IndexType {
    BTREE,
    HASH,
    GIST,
    GIN,
    BRIN,
    SPGIST,
    UNKNOWN
}

enum class SortOrder {
    ASC,
    DESC
}

enum class NullsOrder {
    FIRST,
    LAST
}

/**
 * Database constraint
 */
sealed class Constraint {
    abstract val name: String
    abstract val tableName: String
    abstract val schema: String
    abstract val comment: String?
    abstract val type: String // "PRIMARY_KEY", "FOREIGN_KEY", "UNIQUE", "CHECK"
    
    data class PrimaryKey(
        override val name: String,
        override val tableName: String,
        override val schema: String,
        val columns: List<String>,
        override val comment: String? = null
    ) : Constraint() {
        override val type: String = "PRIMARY_KEY"
    }
    
    data class ForeignKey(
        override val name: String,
        override val tableName: String,
        override val schema: String,
        val columns: List<String>,
        val referencedTable: String,
        val referencedSchema: String,
        val referencedColumns: List<String>,
        val onDelete: ForeignKeyAction? = null,
        val onUpdate: ForeignKeyAction? = null,
        override val comment: String? = null
    ) : Constraint() {
        override val type: String = "FOREIGN_KEY"
    }
    
    data class Unique(
        override val name: String,
        override val tableName: String,
        override val schema: String,
        val columns: List<String>,
        override val comment: String? = null
    ) : Constraint() {
        override val type: String = "UNIQUE"
    }
    
    data class Check(
        override val name: String,
        override val tableName: String,
        override val schema: String,
        val condition: String,
        override val comment: String? = null
    ) : Constraint() {
        override val type: String = "CHECK"
    }
}

enum class ForeignKeyAction {
    NO_ACTION,
    RESTRICT,
    CASCADE,
    SET_NULL,
    SET_DEFAULT
}

/**
 * Database view
 */
data class View(
    val name: String,
    val schema: String,
    val owner: String? = null,
    val definition: String,
    val isMaterialized: Boolean = false,
    val comment: String? = null,
    val dependencies: List<ViewDependency> = emptyList(),
    val columns: List<Column> = emptyList()
) {
    // Helper property for FreeMarker templates
    val materialized: Boolean get() = isMaterialized
}

/**
 * View dependency (table or another view used in view definition)
 */
data class ViewDependency(
    val name: String,
    val schema: String,
    val type: DependencyType
)

enum class DependencyType {
    TABLE,
    VIEW
}

/**
 * Database function or procedure
 */
data class Function(
    val name: String,
    val schema: String,
    val signature: String, // full signature including parameters
    val returnType: String,
    val language: String,
    val body: String? = null,
    val parameters: List<FunctionParameter> = emptyList(),
    val comment: String? = null,
    val isStrict: Boolean = false,
    val isVolatile: Boolean = true,
    val securityDefiner: Boolean = false
)

data class FunctionParameter(
    val name: String,
    val dataType: String,
    val mode: ParameterMode? = null,
    val defaultValue: String? = null
)

enum class ParameterMode {
    IN,
    OUT,
    INOUT,
    VARIADIC
}

/**
 * Database trigger
 */
data class Trigger(
    val name: String,
    val tableName: String,
    val schema: String,
    val events: List<TriggerEvent>,
    val timing: TriggerTiming,
    val functionName: String,
    val functionSchema: String,
    val condition: String? = null,
    val comment: String? = null
)

enum class TriggerEvent {
    INSERT,
    UPDATE,
    DELETE,
    TRUNCATE
}

enum class TriggerTiming {
    BEFORE,
    AFTER,
    INSTEAD_OF
}

/**
 * Database sequence
 */
data class Sequence(
    val name: String,
    val schema: String,
    val owner: String? = null,
    val currentValue: Long? = null,
    val increment: Long = 1,
    val minValue: Long? = null,
    val maxValue: Long? = null,
    val startValue: Long? = null,
    val comment: String? = null
)

/**
 * Database role
 */
data class Role(
    val name: String,
    val isSuperuser: Boolean = false,
    val canCreateDb: Boolean = false,
    val canCreateRole: Boolean = false,
    val canLogin: Boolean = false,
    val memberOf: List<String> = emptyList(),
    val privileges: List<Privilege> = emptyList()
)

/**
 * Privilege on database object
 */
data class Privilege(
    val objectType: ObjectType,
    val objectName: String,
    val objectSchema: String? = null,
    val privilegeType: PrivilegeType,
    val grantee: String
)

enum class ObjectType {
    SCHEMA,
    TABLE,
    VIEW,
    FUNCTION,
    SEQUENCE
}

enum class PrivilegeType {
    SELECT,
    INSERT,
    UPDATE,
    DELETE,
    TRUNCATE,
    REFERENCES,
    TRIGGER,
    EXECUTE,
    USAGE,
    CREATE,
    ALL
}

/**
 * Database extension
 */
data class Extension(
    val name: String,
    val version: String? = null,
    val schema: String? = null
)

/**
 * Database enum type
 */
data class EnumType(
    val name: String,
    val schema: String,
    val owner: String? = null,
    val values: List<String>,
    val comment: String? = null
)
