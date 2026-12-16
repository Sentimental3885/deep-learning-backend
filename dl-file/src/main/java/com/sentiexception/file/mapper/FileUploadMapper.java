package com.sentiexception.file.mapper;

import com.sentiexception.file.domain.po.NewUploadPO;
import com.sentiexception.file.domain.query.CompletedUploadRow;
import com.sentiexception.file.domain.query.FileAssetRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface FileUploadMapper {

    Long findReusableAssetId(
            @Param("sha256") String sha256,
            @Param("fileSize") long fileSize,
            @Param("userId") long userId);

    FileAssetRow findAsset(@Param("sha256") String sha256, @Param("fileSize") long fileSize);

    void reserveAsset(
            @Param("objectKey") String objectKey,
            @Param("sha256") String sha256,
            @Param("fileSize") long fileSize,
            @Param("mimeType") String mimeType);

    void insertDraft(NewUploadPO entity);

    CompletedUploadRow findCompletedUpload(@Param("sessionId") String sessionId, @Param("userId") long userId);
}
