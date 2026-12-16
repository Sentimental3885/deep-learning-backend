package com.sentiexception.academic.domain.vo;

import com.sentiexception.academic.domain.enums.MaterialType;
import com.sentiexception.file.domain.vo.AttachmentVO;
import java.util.List;

public record MaterialVO(long id, long offeringId, MaterialType type, String title, String description, Integer teachingWeek,
                         Integer questionCount, List<String> knowledgePoints, boolean published,
                         List<AttachmentVO> attachments) {}
