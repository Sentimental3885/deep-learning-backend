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
@TableName("academic_offering")
public class OfferingPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long termId;
    private Long courseId;
    private String joinCode;
    private Boolean joinCodeEnabled;
    private Long joinCodeExpiresMs;
}
