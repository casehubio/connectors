package io.casehub.connectors.web;

import io.casehub.platform.api.content.ContentResource;
import org.bytedeco.ffmpeg.avcodec.AVCodecContext;
import org.bytedeco.ffmpeg.avcodec.AVPacket;
import org.bytedeco.ffmpeg.avformat.AVFormatContext;
import org.bytedeco.ffmpeg.avutil.AVFrame;
import org.bytedeco.ffmpeg.swresample.SwrContext;
import org.bytedeco.javacpp.BytePointer;
import org.bytedeco.javacpp.PointerPointer;
import org.bytedeco.javacpp.ShortPointer;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.bytedeco.ffmpeg.global.avcodec.*;
import static org.bytedeco.ffmpeg.global.avformat.*;
import static org.bytedeco.ffmpeg.global.avutil.*;
import static org.bytedeco.ffmpeg.global.swresample.*;

final class AudioExtractor {

    private static final int OUTPUT_SAMPLE_RATE = 16000;

    private AudioExtractor() {}

    static boolean isAvailable() {
        try {
            Class.forName("org.bytedeco.ffmpeg.global.avformat", false,
                          AudioExtractor.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }

    static ContentResource extract(ContentResource video) {
        if (!isAvailable()) {
            throw new AudioExtractionException(
                "Audio extraction requires FFmpeg native libraries (JavaCPP ffmpeg-platform).");
        }
        Path inputPath;
        try {
            inputPath = video.materialize();
        } catch (IOException e) {
            throw new AudioExtractionException("Failed to materialize video for extraction", e);
        }
        return extractFromFile(inputPath);
    }

    private static ContentResource extractFromFile(Path inputFile) {
        AVFormatContext fmtCtx = avformat_alloc_context();
        if (fmtCtx == null) {
            throw new AudioExtractionException("Failed to allocate AVFormatContext");
        }

        try {
            int ret = avformat_open_input(fmtCtx, inputFile.toString(), null, null);
            if (ret < 0) {
                throw new AudioExtractionException("avformat_open_input failed: " + av_err2str(ret));
            }

            try {
                ret = avformat_find_stream_info(fmtCtx, (PointerPointer) null);
                if (ret < 0) {
                    throw new AudioExtractionException("avformat_find_stream_info failed: " + av_err2str(ret));
                }

                int audioStreamIdx = av_find_best_stream(fmtCtx, AVMEDIA_TYPE_AUDIO, -1, -1,
                        (org.bytedeco.ffmpeg.avcodec.AVCodec) null, 0);
                if (audioStreamIdx < 0) {
                    throw new AudioExtractionException("No audio stream found in input");
                }

                var stream = fmtCtx.streams(audioStreamIdx);
                var codecPar = stream.codecpar();

                var codec = avcodec_find_decoder(codecPar.codec_id());
                if (codec == null) {
                    throw new AudioExtractionException("No decoder found for codec ID " + codecPar.codec_id());
                }

                AVCodecContext codecCtx = avcodec_alloc_context3(codec);
                if (codecCtx == null) {
                    throw new AudioExtractionException("Failed to allocate AVCodecContext");
                }

                try {
                    ret = avcodec_parameters_to_context(codecCtx, codecPar);
                    if (ret < 0) {
                        throw new AudioExtractionException("avcodec_parameters_to_context failed: " + av_err2str(ret));
                    }

                    ret = avcodec_open2(codecCtx, codec, (org.bytedeco.ffmpeg.avutil.AVDictionary) null);
                    if (ret < 0) {
                        throw new AudioExtractionException("avcodec_open2 failed: " + av_err2str(ret));
                    }

                    SwrContext swrCtx = swr_alloc();
                    if (swrCtx == null) {
                        throw new AudioExtractionException("Failed to allocate SwrContext");
                    }

                    try {
                        int srcSampleRate = codecCtx.sample_rate();
                        av_opt_set_int(swrCtx, "in_sample_rate", srcSampleRate, 0);
                        av_opt_set_int(swrCtx, "out_sample_rate", OUTPUT_SAMPLE_RATE, 0);
                        av_opt_set_sample_fmt(swrCtx, "in_sample_fmt", codecCtx.sample_fmt(), 0);
                        av_opt_set_sample_fmt(swrCtx, "out_sample_fmt", AV_SAMPLE_FMT_S16, 0);

                        var inLayout = codecCtx.ch_layout();
                        var outLayout = new org.bytedeco.ffmpeg.avutil.AVChannelLayout();
                        av_channel_layout_default(outLayout, 1);

                        swr_alloc_set_opts2(swrCtx, outLayout, AV_SAMPLE_FMT_S16, OUTPUT_SAMPLE_RATE,
                                inLayout, codecCtx.sample_fmt(), srcSampleRate, 0, null);

                        ret = swr_init(swrCtx);
                        if (ret < 0) {
                            throw new AudioExtractionException("swr_init failed: " + av_err2str(ret));
                        }

                        short[] pcmData = readAllSamples(fmtCtx, codecCtx, swrCtx, audioStreamIdx);
                        return writeWav(pcmData, OUTPUT_SAMPLE_RATE);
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

    private static short[] readAllSamples(AVFormatContext fmtCtx, AVCodecContext codecCtx,
                                           SwrContext swrCtx, int streamIdx) {
        AVPacket packet = av_packet_alloc();
        if (packet == null) {
            throw new AudioExtractionException("Failed to allocate AVPacket");
        }
        AVFrame frame = av_frame_alloc();
        if (frame == null) {
            av_packet_free(packet);
            throw new AudioExtractionException("Failed to allocate AVFrame");
        }

        List<short[]> chunks = new ArrayList<>();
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
                            throw new AudioExtractionException("avcodec_receive_frame failed: " + av_err2str(ret));
                        }

                        int outSamples = (int) swr_get_delay(swrCtx, OUTPUT_SAMPLE_RATE) + frame.nb_samples();
                        ShortPointer outBuf = new ShortPointer(outSamples);
                        try {
                            PointerPointer outArr = new PointerPointer(outBuf);
                            int converted = swr_convert(swrCtx, outArr, outSamples,
                                    frame.data(), frame.nb_samples());
                            if (converted > 0) {
                                short[] chunk = new short[converted];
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

            avcodec_send_packet(codecCtx, (AVPacket) null);
            while (true) {
                int ret = avcodec_receive_frame(codecCtx, frame);
                if (ret == AVERROR_EAGAIN() || ret == AVERROR_EOF) break;
                if (ret < 0) break;

                int outSamples = (int) swr_get_delay(swrCtx, OUTPUT_SAMPLE_RATE) + frame.nb_samples();
                ShortPointer outBuf = new ShortPointer(outSamples);
                try {
                    PointerPointer outArr = new PointerPointer(outBuf);
                    int converted = swr_convert(swrCtx, outArr, outSamples,
                            frame.data(), frame.nb_samples());
                    if (converted > 0) {
                        short[] chunk = new short[converted];
                        outBuf.get(chunk);
                        chunks.add(chunk);
                        totalSamples += converted;
                    }
                } finally {
                    outBuf.deallocate();
                }
            }

            ShortPointer flushBuf = new ShortPointer(1024);
            try {
                PointerPointer flushArr = new PointerPointer(flushBuf);
                int flushed = swr_convert(swrCtx, flushArr, 1024, null, 0);
                if (flushed > 0) {
                    short[] chunk = new short[flushed];
                    flushBuf.get(chunk);
                    chunks.add(chunk);
                    totalSamples += flushed;
                }
            } finally {
                flushBuf.deallocate();
            }

            short[] result = new short[totalSamples];
            int offset = 0;
            for (short[] chunk : chunks) {
                System.arraycopy(chunk, 0, result, offset, chunk.length);
                offset += chunk.length;
            }
            return result;
        } finally {
            av_frame_free(frame);
            av_packet_free(packet);
        }
    }

    private static ContentResource writeWav(short[] pcmData, int sampleRate) {
        int dataSize = pcmData.length * 2;
        int fileSize = 44 + dataSize;
        ByteBuffer buf = ByteBuffer.allocate(fileSize).order(ByteOrder.LITTLE_ENDIAN);

        buf.put((byte) 'R').put((byte) 'I').put((byte) 'F').put((byte) 'F');
        buf.putInt(fileSize - 8);
        buf.put((byte) 'W').put((byte) 'A').put((byte) 'V').put((byte) 'E');
        buf.put((byte) 'f').put((byte) 'm').put((byte) 't').put((byte) ' ');
        buf.putInt(16);
        buf.putShort((short) 1);
        buf.putShort((short) 1);
        buf.putInt(sampleRate);
        buf.putInt(sampleRate * 2);
        buf.putShort((short) 2);
        buf.putShort((short) 16);
        buf.put((byte) 'd').put((byte) 'a').put((byte) 't').put((byte) 'a');
        buf.putInt(dataSize);
        for (short sample : pcmData) {
            buf.putShort(sample);
        }

        try {
            Path wavFile = Files.createTempFile("audio-extract-", ".wav");
            Files.write(wavFile, buf.array());
            return ContentResource.of(wavFile, "audio/wav", true);
        } catch (IOException e) {
            throw new AudioExtractionException("Failed to write WAV file", e);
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
