package top.aryun.cloudmusic.ui.theme

import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Add
import top.yukonga.miuix.kmp.icon.extended.AddCircle
import top.yukonga.miuix.kmp.icon.extended.Album
import top.yukonga.miuix.kmp.icon.extended.Blocklist
import top.yukonga.miuix.kmp.icon.extended.ChevronBackward
import top.yukonga.miuix.kmp.icon.extended.ChevronForward
import top.yukonga.miuix.kmp.icon.extended.Clear
import top.yukonga.miuix.kmp.icon.extended.ContactsCircle
import top.yukonga.miuix.kmp.icon.extended.Close
import top.yukonga.miuix.kmp.icon.extended.CloudFill
import top.yukonga.miuix.kmp.icon.extended.Community
import top.yukonga.miuix.kmp.icon.extended.Copy
import top.yukonga.miuix.kmp.icon.extended.Delete
import top.yukonga.miuix.kmp.icon.extended.Download
import top.yukonga.miuix.kmp.icon.extended.Edit
import top.yukonga.miuix.kmp.icon.extended.ExpandLess
import top.yukonga.miuix.kmp.icon.extended.ExpandMore
import top.yukonga.miuix.kmp.icon.extended.Favorites
import top.yukonga.miuix.kmp.icon.extended.Filter
import top.yukonga.miuix.kmp.icon.extended.Folder
import top.yukonga.miuix.kmp.icon.extended.FolderFill
import top.yukonga.miuix.kmp.icon.extended.Hide
import top.yukonga.miuix.kmp.icon.extended.Info
import top.yukonga.miuix.kmp.icon.extended.Link
import top.yukonga.miuix.kmp.icon.extended.Lock
import top.yukonga.miuix.kmp.icon.extended.Messages
import top.yukonga.miuix.kmp.icon.extended.Months
import top.yukonga.miuix.kmp.icon.extended.More
import top.yukonga.miuix.kmp.icon.extended.Mic
import top.yukonga.miuix.kmp.icon.extended.Music
import top.yukonga.miuix.kmp.icon.extended.Ok
import top.yukonga.miuix.kmp.icon.extended.Pause
import top.yukonga.miuix.kmp.icon.extended.Photos
import top.yukonga.miuix.kmp.icon.extended.Play
import top.yukonga.miuix.kmp.icon.extended.Playlist
import top.yukonga.miuix.kmp.icon.extended.Recent
import top.yukonga.miuix.kmp.icon.extended.Refresh
import top.yukonga.miuix.kmp.icon.extended.Remove
import top.yukonga.miuix.kmp.icon.extended.Reply
import top.yukonga.miuix.kmp.icon.extended.Report
import top.yukonga.miuix.kmp.icon.extended.Search
import top.yukonga.miuix.kmp.icon.extended.Send
import top.yukonga.miuix.kmp.icon.extended.Settings
import top.yukonga.miuix.kmp.icon.extended.Share
import top.yukonga.miuix.kmp.icon.extended.Show
import top.yukonga.miuix.kmp.icon.extended.Sort
import top.yukonga.miuix.kmp.icon.extended.Theme
import top.yukonga.miuix.kmp.icon.extended.Timer
import top.yukonga.miuix.kmp.icon.extended.Translate
import top.yukonga.miuix.kmp.icon.extended.Tune
import top.yukonga.miuix.kmp.icon.extended.Unlock
import top.yukonga.miuix.kmp.icon.extended.UploadCloud
import top.yukonga.miuix.kmp.icon.extended.VolumeOff
import top.yukonga.miuix.kmp.icon.extended.VolumeUp
import top.yukonga.miuix.kmp.icon.extended.ZoomOut

private fun shapedIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { data ->
            addPath(pathData = addPathNodes(data), fill = SolidColor(Color.Black))
        }
    }.build()

private val MiuixHomeIcon: ImageVector by lazy {
    shapedIcon(
        "Miuix.Home",
        "M12 3.1c-.28 0-.55.1-.78.28L4.06 9.43c-.44.36-.7.9-.7 1.46V19c0 1.1.9 2 2 2h3.84c.55 0 1-.45 1-1v-4.5c0-.83.67-1.5 1.5-1.5h.6c.83 0 1.5.67 1.5 1.5V20c0 .55.45 1 1 1h3.84c1.1 0 2-.9 2-2v-8.11c0-.56-.26-1.1-.7-1.46l-7.16-6.05c-.23-.18-.5-.28-.78-.28z",
    )
}

private val MiuixTvIcon: ImageVector by lazy {
    shapedIcon(
        "Miuix.Tv",
        "M6.2 4h11.6C19.57 4 21 5.43 21 7.2v7.6c0 1.77-1.43 3.2-3.2 3.2H6.2C4.43 18 3 16.57 3 14.8V7.2C3 5.43 4.43 4 6.2 4z",
        "M8.5 19.6h7c.55 0 1 .45 1 1s-.45 1-1 1h-7c-.55 0-1-.45-1-1s.45-1 1-1z",
    )
}

private val MiuixFeedIcon: ImageVector by lazy {
    shapedIcon(
        "Miuix.Feed",
        "M4 4.5h16c1.1 0 2 .9 2 2v8c0 1.1-.9 2-2 2H4c-1.1 0-2-.9-2-2v-8c0-1.1.9-2 2-2z",
        "M6.5 18.4h11c.6 0 1.1.5 1.1 1.1s-.5 1.1-1.1 1.1h-11c-.6 0-1.1-.5-1.1-1.1s.5-1.1 1.1-1.1z",
    )
}

private val MiuixMenuIcon: ImageVector by lazy {
    shapedIcon(
        "Miuix.Menu",
        "M5 6.4h14a1.1 1.1 0 0 1 0 2.2H5a1.1 1.1 0 0 1 0-2.2z",
        "M5 10.9h14a1.1 1.1 0 0 1 0 2.2H5a1.1 1.1 0 0 1 0-2.2z",
        "M5 15.4h14a1.1 1.1 0 0 1 0 2.2H5a1.1 1.1 0 0 1 0-2.2z",
    )
}

fun miuixIconOf(icon: ImageVector): ImageVector? {
    val key = icon.name.substringAfterLast('.')
    return when (key) {
        "ArrowBack", "KeyboardArrowLeft", "ArrowLeft" -> MiuixIcons.Regular.ChevronBackward
        "ArrowForward", "KeyboardArrowRight", "ArrowRight" -> MiuixIcons.Regular.ChevronForward
        "KeyboardArrowDown", "ExpandMore", "ArrowDropDown" -> MiuixIcons.Regular.ExpandMore
        "KeyboardArrowUp", "ExpandLess", "ArrowDropUp" -> MiuixIcons.Regular.ExpandLess
        "AccountCircle", "Person", "PersonOutline" -> MiuixIcons.Regular.ContactsCircle
        "MoreVert", "MoreHoriz" -> MiuixIcons.Regular.More
        "CalendarMonth", "DateRange", "Event" -> MiuixIcons.Regular.Months
        "Search" -> MiuixIcons.Regular.Search
        "Menu" -> MiuixMenuIcon
        "Home", "HomeFilled" -> MiuixHomeIcon
        "Tv" -> MiuixTvIcon
        "DynamicFeed" -> MiuixFeedIcon
        "Settings" -> MiuixIcons.Regular.Settings
        "Refresh" -> MiuixIcons.Regular.Refresh
        "Close", "Cancel" -> MiuixIcons.Regular.Close
        "Check", "CheckCircle", "Done" -> MiuixIcons.Regular.Ok
        "Add" -> MiuixIcons.Regular.Add
        "AddCircle" -> MiuixIcons.Regular.AddCircle
        "Delete", "DeleteOutline" -> MiuixIcons.Regular.Delete
        "Edit", "Create", "EditNote" -> MiuixIcons.Regular.Edit
        "Info" -> MiuixIcons.Regular.Info
        "Share" -> MiuixIcons.Regular.Share
        "PlayArrow", "PlayCircle" -> MiuixIcons.Regular.Play
        "Pause", "PauseCircle" -> MiuixIcons.Regular.Pause
        "Timer", "AccessTime", "Schedule" -> MiuixIcons.Regular.Timer
        "Cloud", "CloudDownload", "CloudQueue" -> MiuixIcons.Regular.CloudFill
        "Download", "FileDownload" -> MiuixIcons.Regular.Download
        "Upload", "FileUpload", "CloudUpload" -> MiuixIcons.Regular.UploadCloud
        "Lock", "LockOutlined" -> MiuixIcons.Regular.Lock
        "LockOpen" -> MiuixIcons.Regular.Unlock
        "Link", "InsertLink" -> MiuixIcons.Regular.Link
        "ContentCopy" -> MiuixIcons.Regular.Copy
        "Send" -> MiuixIcons.Regular.Send
        "ChatBubbleOutline", "ChatBubble", "Comment", "Message", "Messages" -> MiuixIcons.Regular.Messages
        "Visibility" -> MiuixIcons.Regular.Show
        "VisibilityOff" -> MiuixIcons.Regular.Hide
        "Block" -> MiuixIcons.Regular.Blocklist
        "Palette", "ColorLens" -> MiuixIcons.Regular.Theme
        "Translate", "Language" -> MiuixIcons.Regular.Translate
        "Tune", "Equalizer", "GraphicEq" -> MiuixIcons.Regular.Tune
        "MusicNote", "QueueMusic", "LibraryMusic" -> MiuixIcons.Regular.Music
        "Album" -> MiuixIcons.Regular.Album
        "VideoLibrary", "PlaylistPlay", "PlaylistAdd" -> MiuixIcons.Regular.Playlist
        "Favorite", "FavoriteBorder" -> MiuixIcons.Regular.Favorites
        "Sort" -> MiuixIcons.Regular.Sort
        "FilterList", "FilterAlt" -> MiuixIcons.Regular.Filter
        "Folder", "FolderOpen" -> if (key == "FolderOpen") MiuixIcons.Regular.FolderFill else MiuixIcons.Regular.Folder
        "Image", "Photo", "AddPhotoAlternate" -> MiuixIcons.Regular.Photos
        "Remove" -> MiuixIcons.Regular.Remove
        "Clear" -> MiuixIcons.Regular.Clear
        "History", "Update" -> MiuixIcons.Regular.Recent
        "Group", "Groups" -> MiuixIcons.Regular.Community
        "Reply" -> MiuixIcons.Regular.Reply
        "VolumeUp" -> MiuixIcons.Regular.VolumeUp
        "VolumeOff", "VolumeMute" -> MiuixIcons.Regular.VolumeOff
        "Mic" -> MiuixIcons.Regular.Mic
        "Error", "Warning", "ReportProblem" -> MiuixIcons.Regular.Report
        "ZoomOut" -> MiuixIcons.Regular.ZoomOut
        else -> null
    }
}

@Composable
fun Icon(
    imageVector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    tint: Color = LocalContentColor.current,
) {
    val resolved = if (AppTheme.miuix) miuixIconOf(imageVector) ?: imageVector else imageVector
    androidx.compose.material3.Icon(
        imageVector = resolved,
        contentDescription = contentDescription,
        modifier = modifier,
        tint = tint,
    )
}
