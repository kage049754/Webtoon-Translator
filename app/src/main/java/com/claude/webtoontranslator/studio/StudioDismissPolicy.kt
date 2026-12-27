package com.claude.webtoontranslator.studio

/**
 * A studio session cannot be dismissed while an import or translation is active.
 * The active job must finish or be cancelled before the user can discard the session.
 */
internal object StudioDismissPolicy {
    fun canDismiss(isBusy: Boolean): Boolean = !isBusy
}
