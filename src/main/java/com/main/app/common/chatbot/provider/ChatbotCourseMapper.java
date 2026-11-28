package com.main.app.common.chatbot.provider;

import org.apache.ibatis.annotations.Mapper;

import lombok.Data;

@Mapper
public interface ChatbotCourseMapper {
    Course selectCourse();

    @Data
    class Course {
        private Long id;
        private String title;
        private String content;
    }
}
