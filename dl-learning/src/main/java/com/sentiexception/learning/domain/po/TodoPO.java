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
@TableName("learning_todo")
public class TodoPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String content;
    private Boolean completed;
    private Long createdAtMs;
}
