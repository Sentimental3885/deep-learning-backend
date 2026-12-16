package com.sentiexception.assignment.domain.po;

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
@TableName("coursework_group_task")
public class GroupTaskPO {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long groupId;
    private String title;
    private Long assigneeUserId;
    private String status;
}
