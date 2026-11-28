package com.main.app.official.about.pastor.dto;

import lombok.Data;

import java.util.List;

@Data
public class PastorRequest {
    private String corpName;
    private String businessRegistrationNumber;
    private String chiefName;
    private String phoneNumber;
    private String postalCode;
    private String addressLine1;
    private String addressLine2;
    private String introduction;
    private String displayMode;
    private List<Long> deletedFileIds;
    private Integer attachmentMaxFiles;
}
