package app.socialpost.android.feature.postdetails

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Reply
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.socialpost.android.core.common.DateFormatters
import app.socialpost.android.core.common.UrlValidator
import app.socialpost.android.core.designsystem.EmptyStateView
import app.socialpost.android.core.designsystem.ErrorStateView
import app.socialpost.android.core.designsystem.PostCard
import app.socialpost.android.domain.model.Comment

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostDetailsScreen(
    postId: String,
    onBack: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onOpenComments: (String) -> Unit,
    onReportPost: (String, String) -> Unit,
    viewModel: PostDetailsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(postId) { viewModel.load(postId) }
    LaunchedEffect(state.deletedOrArchived) {
        if (state.deletedOrArchived) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Post") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (state.isOwner) {
                        IconButton(onClick = { viewModel.archivePost(postId) }) {
                            Icon(Icons.Outlined.Archive, contentDescription = "Archive post")
                        }
                        IconButton(onClick = { viewModel.deletePost(postId) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete post")
                        }
                    } else if (state.post != null) {
                        IconButton(onClick = { onReportPost("post", postId) }) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Report post")
                        }
                    }
                }
            )
        }
    ) { padding ->
        when {
            state.isLoading -> Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) { CircularProgressIndicator() }

            state.errorMessage != null && state.post == null -> {
                Column(modifier = Modifier.padding(padding)) {
                    ErrorStateView(message = state.errorMessage!!, onRetry = { viewModel.load(postId) })
                }
            }

            state.post != null -> {
                val post = state.post!!
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        PostCard(
                            post = post,
                            onPostClick = {},
                            onAuthorClick = { onOpenAuthorProfile(post.authorId) },
                            onLikeClick = { viewModel.toggleReaction("like") },
                            onDislikeClick = { viewModel.toggleReaction("dislike") },
                            onCommentClick = { onOpenComments(post.id) },
                            onBookmarkClick = viewModel::toggleBookmark,
                            onShareClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    putExtra(Intent.EXTRA_TEXT, "${post.content}\n\nsocialpost.app/@${post.authorUsername}")
                                    type = "text/plain"
                                }
                                context.startActivity(Intent.createChooser(intent, "Share post"))
                            },
                            onExternalLinkClick = { link ->
                                if (UrlValidator.validateExternalUrl(link.url) == null) {
                                    viewModel.trackExternalLink(post, link)
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link.url)))
                                }
                            }
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Comments (${state.comments.size})", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onOpenComments(post.id) }) {
                                Text("Open Full Thread")
                            }
                        }
                    }

                    if (state.comments.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Outlined.Forum,
                                title = "No comments yet",
                                subtitle = "Start the conversation on this post.",
                                actionLabel = "Add Comment",
                                onAction = { onOpenComments(post.id) }
                            )
                        }
                    } else {
                        items(state.comments.take(5), key = { it.id }) { comment ->
                            CommentCard(
                                comment = comment,
                                isAuthor = comment.authorId == viewModel.currentUserId,
                                onReply = { onOpenComments(post.id) },
                                onDelete = { viewModel.deleteComment(comment.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommentsScreen(
    postId: String,
    onBack: () -> Unit,
    onOpenAuthorProfile: (String) -> Unit,
    onReportComment: (String, String) -> Unit,
    viewModel: PostDetailsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var commentText by remember { mutableStateOf("") }
    var replyTarget by remember { mutableStateOf<Comment?>(null) }

    LaunchedEffect(postId) { viewModel.load(postId) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Comments") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
                    replyTarget?.let { target ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Replying to @${target.authorUsername}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            TextButton(onClick = { replyTarget = null }) { Text("Cancel") }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = commentText,
                            onValueChange = { commentText = it },
                            placeholder = { Text("Write a comment...") },
                            modifier = Modifier.weight(1f).testTag("comment_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = {
                                viewModel.addComment(postId, commentText, replyTarget?.id)
                                commentText = ""
                                replyTarget = null
                            },
                            enabled = !state.isSubmittingComment && commentText.isNotBlank(),
                            modifier = Modifier.testTag("comment_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment")
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (state.comments.isEmpty() && !state.isLoading) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.Forum,
                        title = "Be the first to comment",
                        subtitle = "Share constructive feedback or connect with the creator."
                    )
                }
            }
            items(state.comments, key = { it.id }) { comment ->
                val isReply = comment.parentCommentId != null
                CommentCard(
                    comment = comment,
                    isAuthor = comment.authorId == viewModel.currentUserId,
                    modifier = if (isReply) Modifier.padding(start = 24.dp) else Modifier,
                    onAuthorClick = { onOpenAuthorProfile(comment.authorId) },
                    onReply = { replyTarget = comment },
                    onDelete = { viewModel.deleteComment(comment.id) },
                    onReport = { onReportComment("comment", comment.id) }
                )
            }
        }
    }
}

@Composable
private fun CommentCard(
    comment: Comment,
    isAuthor: Boolean,
    modifier: Modifier = Modifier,
    onAuthorClick: () -> Unit = {},
    onReply: () -> Unit,
    onDelete: () -> Unit,
    onReport: (() -> Unit)? = null
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onAuthorClick, contentPadding = PaddingValues(0.dp)) {
                    Text(
                        text = "@${comment.authorUsername} • ${DateFormatters.relativeTime(comment.createdAt)}",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Row {
                    IconButton(onClick = onReply, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Outlined.Reply, contentDescription = "Reply", modifier = Modifier.size(16.dp))
                    }
                    if (isAuthor) {
                        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete comment", modifier = Modifier.size(16.dp))
                        }
                    } else if (onReport != null) {
                        IconButton(onClick = onReport, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Flag, contentDescription = "Report comment", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            Spacer(Modifier.height(6.dp))
            Text(comment.content, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
