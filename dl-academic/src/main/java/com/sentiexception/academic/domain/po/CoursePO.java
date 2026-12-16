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
@TableName("academic_course")
public class CoursePO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long schoolId;
    private String code;
    private String name;
    private String description;
}
