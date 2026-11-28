package com.homestay.property.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.homestay.property.entity.Room;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface RoomMapper extends BaseMapper<Room> {

    @Select("SELECT * FROM room WHERE id = #{id} FOR UPDATE")
    Room selectByIdForUpdate(@Param("id") Long id);
}
