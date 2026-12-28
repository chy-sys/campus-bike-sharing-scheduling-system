package com.campus.bike.modules.user.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campus.bike.modules.user.entity.CampusPerson;
import org.apache.ibatis.annotations.Mapper;

/**
 * 校园人员信息 Mapper。
 */
@Mapper
public interface CampusPersonMapper extends BaseMapper<CampusPerson> {
}
