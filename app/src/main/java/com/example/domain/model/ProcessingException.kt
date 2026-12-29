package com.example.domain.model

sealed class ProcessingException(
    override val message: String,
    val userTitle: String = "Pemrosesan Gagal",
    cause: Throwable? = null
) : Exception(message, cause) {

    class InvalidSource(message: String, cause: Throwable? = null) :
        ProcessingException(message, "Media Tidak Valid", cause)

    class UnsupportedFormat(message: String) :
        ProcessingException(message, "Format Tidak Didukung")

    class EncodingFailed(message: String, val returnCode: Int? = null, cause: Throwable? = null) :
        ProcessingException(message, "Encoding FFmpeg Gagal", cause)

    class OutputNotConforming(message: String) :
        ProcessingException(message, "Hasil Tidak Memenuhi Standar")

    class Cancelled(message: String = "Proses dibatalkan.") :
        ProcessingException(message, "Dibatalkan")

    class StorageError(message: String, cause: Throwable? = null) :
        ProcessingException(message, "Gagal Menyimpan", cause)
}
