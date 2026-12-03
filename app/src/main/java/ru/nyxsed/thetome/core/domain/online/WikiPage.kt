package ru.nyxsed.thetome.core.domain.online

/** The address of a wiki page by its title. */
fun wikiPageUrl(baseUrl: String, title: String): String =
    // both wikis title the page "Sects & Violets", unlike the name shown in the app
    baseUrl + title.replace(" and ", " & ").replace("&", "%26").replace(" ", "_")
