package com.sentiexception.learning.domain.po;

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
@TableName("learning_note")
public class NotePO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long notebookId;
    private String title;
    private String content;
    private Boolean starred;
    private Long version;
    private Long updatedAtMs;
}
