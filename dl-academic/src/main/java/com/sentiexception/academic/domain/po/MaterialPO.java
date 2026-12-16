package com.sentiexception.academic.domain.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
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
@TableName("academic_material")
public class MaterialPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long offeringId;
    private String type;
    private String title;
    private String description;
    private Integer teachingWeek;
    private Integer questionCount;
    private String knowledgePoints;
    private Boolean published;
}
