package io.casehub.connectors.voice.model;

import org.bytedeco.ffmpeg.avcodec.AVCodecContext;
import org.bytedeco.ffmpeg.avcodec.AVPacket;
import org.bytedeco.ffmpeg.avformat.AVFormatContext;
import org.bytedeco.ffmpeg.avutil.AVFrame;
import org.bytedeco.ffmpeg.swresample.SwrContext;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.DoublePointer;
import org.bytedeco.javacpp.FloatPointer;
import org.bytedeco.javacpp.IntPointer;
import org.bytedeco.javacpp.PointerPointer;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.bytedeco.ffmpeg.global.avcodec.*;
import static org.bytedeco.ffmpeg.global.avformat.*;
import static org.bytedeco.ffmpeg.global.avutil.*;
import static org.bytedeco.ffmpeg.global.swresample.*;

final class FfmpegDecoder {

    private FfmpegDecoder() {}

    static boolean isAvailable() {
        try {
            Class.forName("org.bytedeco.ffmpeg.global.avformat");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static AudioData decode(byte[] audio, AudioFormat format) {
        if (!isAvailable()) {
            throw new AudioDecodeException(
                    "Non-WAV audio format (" + format + ") requires FFmpeg native libraries "
                    + "(JavaCPP ffmpeg-platform). WAV input works without native libraries.");
        }

        Path tempFile = null;
        try {
            String suffix = switch (format) {
                case MP3 -> ".mp3";
                case OGG -> ".ogg";
                case M4A -> ".m4a";
                default -> ".audio";
            };
            tempFile = Files.createTempFile("ffmpeg-in-", suffix);
            Files.write(tempFile, audio);
            return decodeFile(tempFile);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            if (tempFile != null) {
                try { Files.deleteIfExists(tempFile); } catch (IOException ignored) {}
            }
        }
    }

    private static AudioData decodeFile(Path inputFile) {
        AVFormatContext fmtCtx = avformat_alloc_context();
        if (fmtCtx == null) {
            throw new AudioDecodeException("Failed to allocate AVFormatContext");
        }

        try {
            int ret = avformat_open_input(fmtCtx, inputFile.toString(), null, null);
            if (ret < 0) {
                throw new AudioDecodeException("avformat_open_input failed: " + av_err2str(ret));
            }

            try {
                ret = avformat_find_stream_info(fmtCtx, (PointerPointer) null);
                if (ret < 0) {
                    throw new AudioDecodeException("avformat_find_stream_info failed: " + av_err2str(ret));
                }

                int audioStreamIdx = av_find_best_stream(fmtCtx, AVMEDIA_TYPE_AUDIO, -1, -1, (org.bytedeco.ffmpeg.avcodec.AVCodec) null, 0);
                if (audioStreamIdx < 0) {
                    throw new AudioDecodeException("No audio stream found in input");
                }

                var stream = fmtCtx.streams(audioStreamIdx);
                var codecPar = stream.codecpar();

                var codec = avcodec_find_decoder(codecPar.codec_id());
                if (codec == null) {
                    throw new AudioDecodeException("No decoder found for codec ID " + codecPar.codec_id());
                }

                AVCodecContext codecCtx = avcodec_alloc_context3(codec);
                if (codecCtx == null) {
                    throw new AudioDecodeException("Failed to allocate AVCodecContext");
                }

                try {
                    ret = avcodec_parameters_to_context(codecCtx, codecPar);
                    if (ret < 0) {
                        throw new AudioDecodeException("avcodec_parameters_to_context failed: " + av_err2str(ret));
                    }

                    ret = avcodec_open2(codecCtx, codec, (org.bytedeco.ffmpeg.avutil.AVDictionary) null);
                    if (ret < 0) {
                        throw new AudioDecodeException("avcodec_open2 failed: " + av_err2str(ret));
                    }

                    int srcSampleRate = codecCtx.sample_rate();
                    long srcChLayout = codecCtx.ch_layout().nb_channels() > 0
                            ? codecCtx.ch_layout().u_mask()
                            : AV_CH_LAYOUT_MONO;
                    int srcChannels = codecCtx.ch_layout().nb_channels();
                    if (srcChannels <= 0) srcChannels = 1;

                    SwrContext swrCtx = swr_alloc();
                    if (swrCtx == null) {
                        throw new AudioDecodeException("Failed to allocate SwrContext");
                    }

                    try {
                        av_opt_set_int(swrCtx, "in_sample_rate", srcSampleRate, 0);
                        av_opt_set_int(swrCtx, "out_sample_rate", srcSampleRate, 0);
                        av_opt_set_sample_fmt(swrCtx, "in_sample_fmt", codecCtx.sample_fmt(), 0);
                        av_opt_set_sample_fmt(swrCtx, "out_sample_fmt", AV_SAMPLE_FMT_FLT, 0);

                        var inLayout = codecCtx.ch_layout();
                        var outLayout = new org.bytedeco.ffmpeg.avutil.AVChannelLayout();
                        av_channel_layout_default(outLayout, 1);

                        swr_alloc_set_opts2(swrCtx, outLayout, AV_SAMPLE_FMT_FLT, srcSampleRate,
                                inLayout, codecCtx.sample_fmt(), srcSampleRate, 0, null);

                        ret = swr_init(swrCtx);
                        if (ret < 0) {
                            throw new AudioDecodeException("swr_init failed: " + av_err2str(ret));
                        }

                        return readAllSamples(fmtCtx, codecCtx, swrCtx, audioStreamIdx, srcSampleRate);
                    } finally {
                        swr_free(swrCtx);
                    }
                } finally {
                    avcodec_free_context(codecCtx);
                }
            } finally {
                avformat_close_input(fmtCtx);
            }
        } finally {
            avformat_free_context(fmtCtx);
        }
    }

    private static AudioData readAllSamples(AVFormatContext fmtCtx, AVCodecContext codecCtx,
                                             SwrContext swrCtx, int streamIdx, int sampleRate) {
        AVPacket packet = av_packet_alloc();
        AVFrame frame = av_frame_alloc();
        if (packet == null || frame == null) {
            throw new AudioDecodeException("Failed to allocate packet/frame");
        }

        List<float[]> chunks = new ArrayList<>();
        int totalSamples = 0;

        try {
            while (av_read_frame(fmtCtx, packet) >= 0) {
                try {
                    if (packet.stream_index() != streamIdx) continue;

                    int ret = avcodec_send_packet(codecCtx, packet);
                    if (ret < 0) continue;

                    while (true) {
                        ret = avcodec_receive_frame(codecCtx, frame);
                        if (ret == AVERROR_EAGAIN() || ret == AVERROR_EOF) break;
                        if (ret < 0) {
                            throw new AudioDecodeException("avcodec_receive_frame failed: " + av_err2str(ret));
                        }

                        int outSamples = (int) swr_get_delay(swrCtx, sampleRate) + frame.nb_samples();
                        FloatPointer outBuf = new FloatPointer(outSamples);
                        try {
                            PointerPointer outArr = new PointerPointer(outBuf);
                            int converted = swr_convert(swrCtx, outArr, outSamples,
                                    frame.data(), frame.nb_samples());
                            if (converted > 0) {
                                float[] chunk = new float[converted];
                                outBuf.get(chunk);
                                chunks.add(chunk);
                                totalSamples += converted;
                            }
                        } finally {
                            outBuf.deallocate();
                        }
                    }
                } finally {
                    av_packet_unref(packet);
                }
            }

            // flush decoder
            avcodec_send_packet(codecCtx, (AVPacket) null);
            while (true) {
                int ret = avcodec_receive_frame(codecCtx, frame);
                if (ret == AVERROR_EAGAIN() || ret == AVERROR_EOF) break;
                if (ret < 0) break;

                int outSamples = (int) swr_get_delay(swrCtx, sampleRate) + frame.nb_samples();
                FloatPointer outBuf = new FloatPointer(outSamples);
                try {
                    PointerPointer outArr = new PointerPointer(outBuf);
                    int converted = swr_convert(swrCtx, outArr, outSamples,
                            frame.data(), frame.nb_samples());
                    if (converted > 0) {
                        float[] chunk = new float[converted];
                        outBuf.get(chunk);
                        chunks.add(chunk);
                        totalSamples += converted;
                    }
                } finally {
                    outBuf.deallocate();
                }
            }

            // flush resampler
            FloatPointer flushBuf = new FloatPointer(1024);
            try {
                PointerPointer flushArr = new PointerPointer(flushBuf);
                int flushed = swr_convert(swrCtx, flushArr, 1024, null, 0);
                if (flushed > 0) {
                    float[] chunk = new float[flushed];
                    flushBuf.get(chunk);
                    chunks.add(chunk);
                    totalSamples += flushed;
                }
            } finally {
                flushBuf.deallocate();
            }

            float[] result = new float[totalSamples];
            int offset = 0;
            for (float[] chunk : chunks) {
                System.arraycopy(chunk, 0, result, offset, chunk.length);
                offset += chunk.length;
            }
            return new AudioData(result, sampleRate, 1);
        } finally {
            av_frame_free(frame);
            av_packet_free(packet);
        }
    }

    private static String av_err2str(int errnum) {
        byte[] buf = new byte[256];
        BytePointer ptr = new BytePointer(buf.length);
        av_strerror(errnum, ptr, buf.length);
        String s = ptr.getString();
        ptr.deallocate();
        return s;
    }
}
