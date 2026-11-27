package com.barryburgle.gameapp.service.csv

import android.os.Environment
import android.util.Log
import com.opencsv.CSVReader
import com.opencsv.CSVWriter
import java.io.File
import java.io.FileNotFoundException
import java.io.FileReader
import java.io.FileWriter
import java.text.SimpleDateFormat
import java.util.Date

abstract class AbstractCsvService<T : Any> {

    private var exportObjects: List<T>? = null

    protected abstract fun exportSingleRow(singleObject: T): Array<String>

    protected abstract fun generateHeader(): Array<String>

    protected abstract fun mapImportRow(fields: Array<String>): T
    abstract fun getBackupFileName(): String

    val localPath = Environment.getExternalStorageDirectory()

    fun setExportObjects(list: List<T>) {
        exportObjects = list
    }

    fun exportRows(
        exportFolder: String, filename: String, exportHeader: Boolean
    ) {
        val exportDir = File(localPath, "/$exportFolder")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }
        val file = File(
            exportDir, filename + SimpleDateFormat("_yyyy_MM_dd_HH_mm'.csv'").format(Date())
        )
        try {
            file.createNewFile()
            val csvWrite = CSVWriter(FileWriter(file))
            if (exportHeader) {
                val exportArrayHeader = generateHeader()
                csvWrite.writeNext(exportArrayHeader)
            }
            for (singleObject in exportObjects!!) {
                val exportArrayRow = exportSingleRow(singleObject)
                csvWrite.writeNext(exportArrayRow)
            }
            csvWrite.close()
        } catch (sqlEx: Exception) {
            Log.e("MainActivity", sqlEx.message, sqlEx)
        }
    }

    fun listFileNamesLike(folder: String, prefix: String, outputPath: Boolean): List<String> {
        return try {
            File("$localPath/$folder")
                .listFiles { _, name -> name.startsWith(prefix + "_") }
                ?.filter { it.isFile }
                ?.sortedByDescending { it.name }
                ?.map {
                    if (outputPath) it.absolutePath else it.name
                }
                ?: emptyList()
        } catch (e: Exception) {
            Log.e("MainActivity", e.message, e)
            emptyList()
        }
    }

    fun cleanBackupFolder(folder: String, leaveLast: Int) {
        val filenames = listFileNamesLike(
            folder,
            getBackupFileName(),
            true
        ).drop(leaveLast)
        filenames.forEach { filename ->
            try {
                File(filename).delete()
            } catch (e: Exception) {
                Log.e("MainActivity", e.message, e)
            }
        }
    }

    fun validateExportedFileAgainstExportState(
        folder: String,
        importHeader: Boolean,
        filenamePrefix: String
    ): Boolean {
        val filenames = listFileNamesLike(folder, filenamePrefix, false)
        if (filenames.isEmpty()) {
            return exportObjects.isNullOrEmpty()
        }
        // Compare every data row of the whole file, in order, with the rows we
        // would write now. Only the header (when present) is skipped, and only
        // line endings are normalized, because OpenCSV rewrites "\r\n" (and lone
        // "\r") inside quoted fields as "\n" when reading. This keeps the check
        // resistant to the CSV round-trip while still validating the entire
        // history stored in the file, not just its most recent rows.
        val expectedRows = (exportObjects ?: emptyList()).map { exportSingleRow(it) }
        val exportedRows = try {
            readRawRows(folder, filenames[0], importHeader)
        } catch (e: FileNotFoundException) {
            return false
        }
        return canonicalRowsAreValid(
            exportedCanonicalRows = exportedRows.canonicalRows(),
            expectedCanonicalRows = expectedRows.canonicalRows(),
        )
    }

    /**
     * Reads the raw rows of a CSV file without mapping them to model objects.
     * The header is the only row that can be skipped; every data row in the
     * file is returned so the validation can check the whole file.
     */
    private fun readRawRows(
        folder: String, filename: String, importHeader: Boolean
    ): List<Array<String>> {
        val fullPath = "$localPath/$folder/$filename"
        if (!File(fullPath).exists()) {
            throw FileNotFoundException("File '$folder/$filename' not found")
        }
        val rows = CSVReader(FileReader(fullPath)).use { it.readAll() }
        return if (importHeader && rows.isNotEmpty()) rows.drop(1) else rows
    }

    private fun canonicalRowsAreValid(
        exportedCanonicalRows: List<List<String>>,
        expectedCanonicalRows: List<List<String>>,
    ): Boolean {
        if (exportedCanonicalRows.size != expectedCanonicalRows.size) {
            return false
        }
        for (rowIndex in expectedCanonicalRows.indices) {
            val expectedRow = expectedCanonicalRows[rowIndex]
            val exportedRow = exportedCanonicalRows[rowIndex]
            if (expectedRow.size != exportedRow.size) {
                return false
            }
            for (colIndex in expectedRow.indices) {
                if (expectedRow[colIndex] != exportedRow[colIndex]) {
                    return false
                }
            }
        }
        return true
    }

    /**
     * Canonical representation of the exported rows, used only for comparison.
     * Normalizes the line endings that OpenCSV changes on read. Rows keep their
     * order and every field is compared, so the whole file is checked exactly.
     */
    private fun List<Array<String>>.canonicalRows(): List<List<String>> =
        map { row ->
            row.map { field -> field.replace("\r\n", "\n").replace('\r', '\n') }
        }

    fun importRows(
        importFolder: String, filename: String, importHeader: Boolean, rowLimit: Int? = null
    ): List<T> {
        val fullPath = "$localPath/$importFolder/$filename"
        if (!File(fullPath).exists()) {
            throw FileNotFoundException("File '$importFolder/$filename' not found")
        }
        val csvReader = CSVReader(FileReader(fullPath))
        var listOfStrings: List<Array<String>> = emptyList()
        listOfStrings = csvReader.readAll()
        val startCount: Int = if (importHeader) 1 else 0
        var exportObjects: MutableList<T> = mutableListOf()
        var lastIndex = listOfStrings.lastIndex
        if (rowLimit != null) {
            lastIndex = rowLimit
        }
        if (lastIndex >= startCount && lastIndex < listOfStrings.size) {
            for (index in startCount..lastIndex) {
                val row = listOfStrings.get(index)
                if (row != null && row.isNotEmpty()) {
                    exportObjects.add(mapImportRow(row))
                }
            }
        }
        return exportObjects
    }

    protected fun importLong(longAsString: String): Long? {
        try {
            return longAsString.toLong()
        } catch (e: NumberFormatException) {
            return null
        }
    }

    protected fun cleaEmptyField(field: String?): String {
        return field ?: ""
    }
}