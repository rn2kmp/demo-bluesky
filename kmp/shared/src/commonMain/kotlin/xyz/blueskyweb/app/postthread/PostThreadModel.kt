package xyz.blueskyweb.app.postthread

data class ThreadAppearance(
    val foreground: Int,
    val muted: Int,
    val controls: Int,
    val background: Int,
    val border: Int,
    val surface: Int,
    val primary: Int,
    val like: Int,
    val repost: Int,
    val negative: Int,
    val textScale: Double,
    val useInter: Boolean,
)

data class ThreadAction(
    val id: String,
    val label: String,
    val icon: String = "",
    val value: String = "",
    val selected: Boolean = false,
    val disabled: Boolean = false,
    val destructive: Boolean = false,
)

data class ThreadText(
    val text: String,
    val target: String?,
)

data class ThreadMedia(
    val kind: String,
    val source: String,
    val thumbnail: String,
    val title: String,
    val description: String,
    val aspectRatio: Double,
    val target: String,
)

data class ThreadRow(
    val key: String,
    val kind: String,
    val depth: Int,
    val author: String,
    val handle: String,
    val avatar: String?,
    val verification: String,
    val timestamp: String,
    val text: List<ThreadText>,
    val media: List<ThreadMedia>,
    val controls: List<ThreadAction>,
    val stats: List<ThreadAction>,
    val knownLikers: ThreadKnownLikers?,
    val follow: ThreadAction?,
    val parentLine: Boolean,
    val childLine: Boolean,
    val indent: Int,
    val notice: String,
    val hideContent: Boolean,
    val canReveal: Boolean,
    val mediaNotice: String,
    val canRevealMedia: Boolean,
    val postNumber: String,
    val translation: String,
    val translateAction: ThreadAction?,
    val dateActions: List<ThreadAction>,
)

data class ThreadKnownLikers(
    val avatars: List<ThreadLikerAvatar>,
    val label: String,
    val text: List<ThreadText>,
)

data class ThreadLikerAvatar(val url: String?)

data class ThreadConfirmation(
    val title: String,
    val description: String,
    val confirmLabel: String,
    val cancelLabel: String,
    val destructive: Boolean,
)

data class ThreadScreen(
    val title: String,
    val backLabel: String,
    val optionsLabel: String,
    val showLabel: String,
    val hideLabel: String,
    val closeLabel: String,
    val imageLabel: String,
    val altLabel: String,
    val showMoreLabel: String,
    val replyLabel: String,
    val replyAvatar: String?,
    val errorTitle: String,
    val errorMessage: String,
    val retryLabel: String,
    val rows: List<ThreadRow>,
    val options: List<ThreadAction>,
    val activeMenu: List<ThreadAction>,
    val menuKey: String,
    val confirmation: ThreadConfirmation?,
    val showReplyPrompt: Boolean,
    val tree: Boolean,
    val anchorSpace: Int,
)
