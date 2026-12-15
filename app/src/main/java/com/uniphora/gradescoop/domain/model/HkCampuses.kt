package com.uniphora.gradescoop.domain.model

/** Hong Kong’s eight UGC-funded universities, plus Other for custom names. */
object HkCampuses {
    const val OTHER = "Other"

    val universities: List<String> = listOf(
        "The University of Hong Kong",
        "The Chinese University of Hong Kong",
        "The Hong Kong University of Science and Technology",
        "City University of Hong Kong",
        "The Hong Kong Polytechnic University",
        "Hong Kong Baptist University",
        "Lingnan University",
        "The Education University of Hong Kong"
    )

    val dropdownOptions: List<String> = universities + OTHER

    fun selectionFor(name: String): String =
        if (name in universities) name else OTHER
}
