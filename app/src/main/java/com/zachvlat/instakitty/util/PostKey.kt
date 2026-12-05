package com.zachvlat.instakitty.util

import com.zachvlat.instakitty.data.remote.Post

fun postKey(post: Post): String =
    post.shortcode
        ?: post.id
        ?: post.imageUrl
        ?: post.images?.firstOrNull()?.imageUrl
        ?: post.videoUrl
        ?: post.videoThumbnail
        ?: post.thumbnail
        ?: "post_${post.hashCode()}"
