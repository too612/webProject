package com.main.app.common.scheduler;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface ScopedSchedulerRegistrationMapper {
    List<ScopedSchedulerDefinition> getActiveDefinitions();
}
