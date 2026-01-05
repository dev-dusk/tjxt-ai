package com.tianji.aigc.service.impl;

import com.github.houbb.opencc4j.util.ZhConverterUtil;
import com.tianji.aigc.service.AudioService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.ai.audio.transcription.AudioTranscriptionPrompt;
import org.springframework.ai.audio.transcription.AudioTranscriptionResponse;
import org.springframework.ai.openai.OpenAiAudioSpeechModel;
import org.springframework.ai.openai.OpenAiAudioTranscriptionModel;
import org.springframework.ai.openai.audio.speech.SpeechPrompt;
import org.springframework.ai.openai.audio.speech.SpeechResponse;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.method.annotation.ResponseBodyEmitter;
import reactor.core.publisher.Flux;

import java.io.IOException;

@Slf4j
@Service
@RequiredArgsConstructor
public class AudioServiceImpl implements AudioService {

    private final OpenAiAudioSpeechModel openAiAudioSpeechModel;
    private final OpenAiAudioTranscriptionModel openAiAudioTranscriptionModel;

    /**
     * 文字转语音（TTS）
     *
     * @param text 待合成的文本内容
     * @return 异步响应输出
     */
    @Override
    public ResponseBodyEmitter ttsStream(String text) {
        ResponseBodyEmitter responseBodyEmitter = new ResponseBodyEmitter();
        log.info("开始合成语音{}", text);
        SpeechPrompt speechPrompt = new SpeechPrompt(text);
        Flux<SpeechResponse> speechResponseFlux = openAiAudioSpeechModel.stream(speechPrompt);
        // 订阅相应流并发送数据
        speechResponseFlux.subscribe(speechResponse -> {
            try {
                byte[] output = speechResponse.getResult().getOutput();
                responseBodyEmitter.send(output);
            } catch (IOException e) {
                responseBodyEmitter.completeWithError(e);
            }
        }, responseBodyEmitter::completeWithError, responseBodyEmitter::complete);
        return responseBodyEmitter;
    }

    /**
     * 语音转文字（STT）
     * @param audioFile 音频文件
     * @return 识别结果文本
     */
    @Override
    public String stt(MultipartFile audioFile) {
        Resource resource = audioFile.getResource();
        AudioTranscriptionPrompt transcriptionPrompt = new AudioTranscriptionPrompt(resource);
        AudioTranscriptionResponse response = openAiAudioTranscriptionModel.call(transcriptionPrompt);
        String output = response.getResult().getOutput();
        return ZhConverterUtil.toSimple(output);
    }




}
