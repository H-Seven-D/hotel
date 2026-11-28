package com.homestay.customer.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("customer")
public class Customer {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String name;
    private String phone;
    private Long userId;
    private String idCard;
    private String email;
    private String remark;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}


