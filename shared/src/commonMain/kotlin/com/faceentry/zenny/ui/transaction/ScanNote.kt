package com.faceentry.zenny.ui.transaction

/** What the last receipt scan did, for the note above the form. */
enum class ScanNote {
    /** Something was read; the amount, date and items want a look before saving. */
    Filled,
    /** Text was read, but no total among it. */
    NoTotal,
    /** The photo had no readable text. */
    NothingRead,
    /** The scanner or recogniser couldn't run. */
    Failed
}
