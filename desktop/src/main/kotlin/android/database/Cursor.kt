package android.database

import java.io.Closeable

/** android.database.Cursor (only what reading a few columns needs). */
interface Cursor : Closeable {
    val count: Int
    val position: Int
    val columnNames: Array<String>
    val isClosed: Boolean
    fun moveToFirst(): Boolean
    fun moveToNext(): Boolean
    fun moveToPosition(position: Int): Boolean
    fun getColumnIndex(columnName: String): Int
    fun getColumnIndexOrThrow(columnName: String): Int
    fun getString(columnIndex: Int): String?
    fun getLong(columnIndex: Int): Long
    fun getInt(columnIndex: Int): Int
    fun getFloat(columnIndex: Int): Float = getString(columnIndex)?.toFloatOrNull() ?: 0f
    fun isNull(columnIndex: Int): Boolean
}

/** A cursor over rows held in memory. */
class MatrixCursor(override val columnNames: Array<String>) : Cursor {
    private val rows = ArrayList<Array<Any?>>()
    override var position = -1
        private set
    override var isClosed = false
        private set

    fun addRow(values: Array<Any?>) { rows += values }
    fun addRow(values: Iterable<Any?>) { rows += values.toList().toTypedArray() }

    override val count: Int get() = rows.size
    override fun moveToFirst() = moveToPosition(0)
    override fun moveToNext() = moveToPosition(position + 1)
    override fun moveToPosition(position: Int): Boolean {
        this.position = position.coerceIn(-1, rows.size)
        return this.position in rows.indices
    }
    override fun getColumnIndex(columnName: String) = columnNames.indexOf(columnName)
    override fun getColumnIndexOrThrow(columnName: String) = getColumnIndex(columnName).also { require(it >= 0) { "column '$columnName' does not exist" } }
    private fun value(i: Int): Any? = rows[position][i]
    override fun getString(columnIndex: Int) = value(columnIndex)?.toString()
    override fun getLong(columnIndex: Int) = (value(columnIndex) as? Number)?.toLong() ?: value(columnIndex)?.toString()?.toLongOrNull() ?: 0L
    override fun getInt(columnIndex: Int) = getLong(columnIndex).toInt()
    override fun isNull(columnIndex: Int) = value(columnIndex) == null
    override fun close() { isClosed = true }
}
