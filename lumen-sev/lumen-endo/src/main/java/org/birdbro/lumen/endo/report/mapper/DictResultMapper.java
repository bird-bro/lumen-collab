package org.birdbro.lumen.endo.report.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * Read-only membership lookup over the shared dict tables for pathology result
 * vocabularies.
 *
 * @author birdbro
 */
@Mapper
public interface DictResultMapper {

    /** 1 when the value is a live, enabled detail of the given live catalogue. */
    @Select("SELECT COUNT(1) FROM public.dict_detail d "
            + "JOIN public.dict_catal c ON c.id = d.ca_id "
            + "WHERE c.id = #{caId} AND c.enable = 1 AND c.deleted = 0 "
            + "AND d.value = #{value} AND d.enable = 1 AND d.deleted = 0")
    int countLiveDictValue(@Param("caId") int caId, @Param("value") String value);
}
