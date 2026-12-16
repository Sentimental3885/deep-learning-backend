package com.sentiexception.academic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.sentiexception.academic.domain.dto.MaterialDTO;
import com.sentiexception.academic.domain.dto.MaterialVisibilityDTO;
import com.sentiexception.academic.domain.po.MaterialPO;
import com.sentiexception.academic.domain.query.MaterialRow;
import com.sentiexception.framework.context.LoginPrincipal;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MaterialMapper extends BaseMapper<MaterialPO> {

    int updateVisibility(
            @Param("input") MaterialVisibilityDTO input,
            @Param("materialId") long materialId,
            @Param("offeringId") long offeringId);

    Optional<Long> findDownloadOffering(
            @Param("contextId") long contextId,
            @Param("uploadId") long uploadId,
            @Param("actor") LoginPrincipal actor);

    int updateMaterial(
            @Param("id") Long id,
            @Param("offeringId") long offeringId,
            @Param("input") MaterialDTO input,
            @Param("title") String title,
            @Param("pointsJson") String pointsJson);

    int deleteAttachments(@Param("id") Long id);

    int insertAttachment(@Param("id") Long id, @Param("uploadId") long uploadId, @Param("position") int position);

    List<Long> findAttachmentIds(@Param("id") long id);

    Optional<MaterialRow> findMaterial(
            @Param("id") long id,
            @Param("offeringId") long offeringId,
            @Param("publishedOnly") boolean publishedOnly);

    Long countMaterials(
            @Param("offeringId") long offeringId,
            @Param("name") String name,
            @Param("actor") LoginPrincipal actor);

    List<MaterialRow> findMaterials(
            @Param("offeringId") long offeringId,
            @Param("name") String name,
            @Param("actor") LoginPrincipal actor,
            @Param("size") int size,
            @Param("offset") long offset);
}
