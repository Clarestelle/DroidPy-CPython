package org.droidpy.next.runtime

/** Result of coordinating an early Run tap with app and workspace startup. */
internal enum class RunStartupDecision {
    WAIT,
    START,
    RUNTIME_FAILED,
    WORKSPACE_FAILED
}

internal fun evaluateRunStartup(
    runtimeReady: Boolean,
    runtimeStartupComplete: Boolean,
    workspaceReady: Boolean,
    workspaceLoadComplete: Boolean
): RunStartupDecision = when {
    runtimeReady && workspaceReady -> RunStartupDecision.START
    runtimeStartupComplete && !runtimeReady -> RunStartupDecision.RUNTIME_FAILED
    workspaceLoadComplete && !workspaceReady -> RunStartupDecision.WORKSPACE_FAILED
    else -> RunStartupDecision.WAIT
}
