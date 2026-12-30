package org.birdbro.lumen.system.setting.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * Read-only lookup over the shared dict tables. The catalogue is id-anchored
 * because V12 removed the dict_catal code column; 1038 is the stable seed id.
 *
 * @author birdbro
 */
@Mapper
public interface DictTagColorMapper {

    /** 1 when the value is a live, enabled detail of the tag-color catalogue id 1038. */
    @Select("SELECT COUNT(1) FROM public.dict_detail d "
            + "JOIN public.dict_catal c ON c.id = d.ca_id "
            + "WHERE c.id = 1038 AND c.enable = 1 AND c.deleted = 0 "
            + "AND d.value = #{tagColor} AND d.enable = 1 AND d.deleted = 0")
    int countLiveTagColor(@Param("tagColor") String tagColor);
}
