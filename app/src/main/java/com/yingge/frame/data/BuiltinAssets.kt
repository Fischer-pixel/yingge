package com.yingge.frame.data

/**
 * 公网参考音频资产。
 *
 * 链接来自阿里云百炼 CosyVoice 官方音色试听页，与第三方平台的配音/口播音色同源；
 * 可直接作为 HappyWan / Wan3.0 的 reference_audio 使用。链接公开可访问，音色版权归阿里云。
 */
data class AudioAsset(
    val name: String,
    val tag: String,
    val url: String,
    val source: String = "百炼官方音色试听 · 第三方平台配音同源"
)

val BUILTIN_AUDIO_ASSETS = listOf(
    AudioAsset(
        "龙安洋", "阳光男声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20251117/khzqvb/%E9%BE%99%E5%AE%89%E6%B4%8B.mp3"
    ),
    AudioAsset(
        "龙安欢", "元气女声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20251117/lolnxw/%E9%BE%99%E5%AE%89%E6%AC%A2.mp3"
    ),
    AudioAsset(
        "龙小淳", "知性女声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20260105/flmrpr/%E9%BE%99%E5%B0%8F%E6%B7%B3.mp3"
    ),
    AudioAsset(
        "龙飞", "磁性男声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20260105/noojqr/%E9%BE%99%E9%A3%9E.mp3"
    ),
    AudioAsset(
        "龙呼呼", "童声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20251117/qxsnvh/%E9%BE%99%E5%91%BC%E5%91%BC.mp3"
    ),
    AudioAsset(
        "Riko", "二次元日语女声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20260128/vbcvdf/Riko.mp3"
    ),
    AudioAsset(
        "loongandy", "美式英文男声",
        "https://help-static-aliyun-doc.aliyuncs.com/file-manage-files/zh-CN/20260410/anhpgt/loongandy.wav"
    )
)
