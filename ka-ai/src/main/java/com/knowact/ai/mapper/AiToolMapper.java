package com.knowact.ai.mapper;

import com.knowact.ai.entity.AiTool;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * AI 工具配置表（t_ai_tool）的 MyBatis Mapper
 */
@Mapper
public interface AiToolMapper {

    @Select("select * from t_ai_tool order by id")
    List<AiTool> listAll();

    @Select("select * from t_ai_tool where enabled = 1 and whitelisted = 1 order by id")
    List<AiTool> listWhitelisted();

    @Select("select * from t_ai_tool where id = #{id}")
    AiTool findById(Long id);

    @Update("update t_ai_tool set enabled = #{enabled}, whitelisted = #{whitelisted}, updated_at = now() where id = #{id}")
    int update(@Param("id") Long id, @Param("enabled") Integer enabled, @Param("whitelisted") Integer whitelisted);
}
