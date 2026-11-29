package com.main.app.official.about.contribution;

import com.main.app.official.about.contribution.dto.ContributionDto;
import com.main.app.official.about.contribution.dto.ContributionDto.Account;
import com.main.app.official.about.contribution.dto.ContributionDto.Rule;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;

@Mapper
public interface ContributionMapper {

    /** 고정 헌금 안내 문구를 조회한다. */
    ContributionDto selectInfo();

    /** 챗봇과 공유하는 고정 계좌 목록을 조회한다. */
    List<Account> selectAccounts();

    /** 챗봇과 공유하는 고정 송금자명 규칙을 조회한다. */
    List<Rule> selectRules();
}
