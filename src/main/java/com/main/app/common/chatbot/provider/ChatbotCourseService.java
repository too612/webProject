package com.main.app.common.chatbot.provider;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.main.app.common.chatbot.provider.ChatbotCourseMapper.Course;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ChatbotCourseService {
    private final ChatbotCourseMapper mapper;

    @Transactional(readOnly = true)
    public Course getCourse() {
        return mapper.selectCourse();
    }
}
