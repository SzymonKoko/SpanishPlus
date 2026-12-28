package io.github.szymonkoko.spanishplus.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import io.github.szymonkoko.spanishplus.R
import io.github.szymonkoko.spanishplus.domain.content.CefrLevel
import io.github.szymonkoko.spanishplus.domain.content.Skill
import io.github.szymonkoko.spanishplus.domain.placement.SkillResult

@get:StringRes
val CefrLevel.labelRes: Int
    get() = when (this) {
        CefrLevel.PRE_A1 -> R.string.cefr_pre_a1
        CefrLevel.A1 -> R.string.cefr_a1
        CefrLevel.A2 -> R.string.cefr_a2
        CefrLevel.B1 -> R.string.cefr_b1
        CefrLevel.B2 -> R.string.cefr_b2
    }

@get:StringRes
val Skill.labelRes: Int
    get() = when (this) {
        Skill.VOCABULARY -> R.string.skill_vocabulary
        Skill.GRAMMAR -> R.string.skill_grammar
        Skill.READING -> R.string.skill_reading
        Skill.LISTENING -> R.string.skill_listening
    }

@get:DrawableRes
private val Skill.iconRes: Int
    get() = when (this) {
        Skill.VOCABULARY -> R.drawable.ic_star
        Skill.GRAMMAR -> R.drawable.ic_pencil
        Skill.READING -> R.drawable.ic_learn
        Skill.LISTENING -> R.drawable.ic_ear
    }

/** Shown while the bundled content is read for the first time. */
@Composable
fun LoadingText(modifier: Modifier = Modifier) {
    Body(stringResource(R.string.loading), modifier)
}

/** Shows each skill on its own. There is no overall score on purpose. */
@Composable
fun SkillResults(skills: List<SkillResult>, modifier: Modifier = Modifier) {
    AppCard(modifier) {
        skills.forEach { skill ->
            InfoRow(skill.skill.iconRes, Modifier.semantics(mergeDescendants = true) {}) {
                AppText(stringResource(skill.skill.labelRes), style = MaterialTheme.typography.titleSmall)
                Note(summaryOf(skill))
            }
        }
    }
}

@Composable
private fun summaryOf(skill: SkillResult): String {
    if (!skill.hasContent) return stringResource(R.string.skill_no_content)
    if (!skill.assessed) return stringResource(R.string.skill_not_assessed)
    val score = stringResource(R.string.skill_score, skill.correct, skill.answered)
    val gap = skill.firstGap?.let {
        stringResource(R.string.skill_first_gap, it.titlePl, stringResource(it.cefr.labelRes))
    } ?: stringResource(R.string.skill_no_gap)
    return "$score\n$gap"
}
