package com.sentiexception.assignment.domain.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.math.BigDecimal;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@TableName("coursework_assignment")
public class AssignmentPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long offeringId;
    private String title;
    private String requirements;
    private String submissionInstructions;
    private String gradingInstructions;
    private Long dueAtMs;
    private BigDecimal maxScore;
    private Long publishedAtMs;
    private String type;
}
