package ru.nyxsed.thetome.core.data

import android.content.Context
import android.content.res.Configuration
import dagger.hilt.android.qualifiers.ApplicationContext
import ru.nyxsed.thetome.R
import ru.nyxsed.thetome.core.domain.models.Role
import ru.nyxsed.thetome.core.domain.models.RoleType
import ru.nyxsed.thetome.core.domain.models.Scenery
import ru.nyxsed.thetome.core.domain.models.online.RoleCard
import ru.nyxsed.thetome.core.domain.models.online.RoleText
import ru.nyxsed.thetome.core.domain.models.online.ScriptCard
import ru.nyxsed.thetome.core.domain.models.online.ScriptText
import ru.nyxsed.thetome.core.domain.online.wikiPageUrl
import ru.nyxsed.thetome.core.domain.repository.RoleCardFactory
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

class AndroidRoleCardFactory @Inject constructor(
    @ApplicationContext private val context: Context,
) : RoleCardFactory {

    /** Contexts that read the string resources of one language, whatever the phone's one is. */
    private val contexts = ConcurrentHashMap<String, Context>()

    // the same language Android picks for the string resources
    override val locale: String
        get() = if (context.resources.configuration.locales[0].language == "ru") "ru" else "en"

    override fun script(scenery: Scenery): ScriptCard {
        val own = locale
        return ScriptCard(
            locale = own,
            name = scriptName(context, scenery),
            // the wiki address is a string resource, so it follows the language too
            wikiUrl = scriptWikiUrl(context, scenery),
            // the server knows no Fabled, they are not part of a script anyway
            roles = scenery.roles.filter { it.type != RoleType.FABLED }.map(::card),
            translations = otherLanguages(own).associateWith { language ->
                val localized = contextFor(language)
                ScriptText(scriptName(localized, scenery), scriptWikiUrl(localized, scenery))
            },
        )
    }

    override fun card(role: Role) = RoleCard(
        // the server keeps a copy of the app's images under the drawable names
        key = context.resources.getResourceEntryName(role.iconRes),
        name = context.getString(role.roleName),
        ability = context.getString(role.ability),
        // a traveller's alignment is the host's secret choice, the app doesn't store it
        team = role.type.name.lowercase(),
        // every player reads the role in the language of their own browser
        translations = otherLanguages(locale).associateWith { language ->
            val localized = contextFor(language)
            RoleText(localized.getString(role.roleName), localized.getString(role.ability))
        },
    )

    private fun scriptName(context: Context, scenery: Scenery) = context.getString(scenery.sceneryNameRes)

    private fun scriptWikiUrl(context: Context, scenery: Scenery) =
        wikiPageUrl(context.getString(R.string.url_wiki), scriptName(context, scenery))

    private fun otherLanguages(own: String) = LANGUAGES - own

    // strings depend only on the locale, so one context per language is enough
    private fun contextFor(language: String): Context = contexts.getOrPut(language) {
        val configuration = Configuration(context.resources.configuration)
        configuration.setLocale(Locale.forLanguageTag(language))
        context.createConfigurationContext(configuration)
    }

    private companion object {
        /** The languages of the app's string resources, which the server also knows. */
        val LANGUAGES = listOf("ru", "en")
    }
}
