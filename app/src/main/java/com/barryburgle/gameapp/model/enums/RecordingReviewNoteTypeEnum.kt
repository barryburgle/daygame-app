package com.barryburgle.gameapp.model.enums

enum class RecordingReviewNoteTypeEnum(private val field: String) : FieldEnum {
    POSITIVE("✅ Well done"),
    NEGATIVE("❌ Mistake");

    override fun getField(): String {
        return field
    }
}