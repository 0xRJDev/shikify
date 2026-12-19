import util.AnyPatch

/** The bundle holds patches for several apps; Boost's validators check Boost's patches only. */
fun Set<AnyPatch>.boostOnly(): Set<AnyPatch> =
    filter { patch -> patch.compatibility?.any { it.packageName == "com.rubenmayayo.reddit" } ?: true }.toSet()
