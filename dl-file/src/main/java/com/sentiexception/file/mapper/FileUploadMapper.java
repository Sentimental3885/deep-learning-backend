package com.sentiexception.file.mapper;

import com.sentiexception.file.domain.po.FileAssetPO;
import com.sentiexception.file.domain.po.NewUploadPO;
import com.sentiexception.file.domain.query.CompletedUploadRow;
import org.apache.ibatis.annotations.*;

@Mapper
public interface FileUploadMapper {

    @Select("""
            SELECT a.id
            FROM file_asset a
            WHERE a.sha256 = #{sha256}
              AND a.file_size = #{fileSize}
              AND a.status = 0
              AND EXISTS (
                  SELECT 1
                  FROM file_upload u
                  WHERE u.asset_id = a.id
                    AND u.user_id = #{userId}
                    AND u.status IN (0, 1)
                    AND u.delete_time IS NULL
              )
            FOR SHARE
            """)
    Long findReusableAssetId(@Param("sha256") String sha256, @Param("fileSize") long fileSize,
                             @Param("userId") long userId);

    @Select("""
            SELECT id, object_key, status
            FROM file_asset
            WHERE sha256 = #{sha256} AND file_size = #{fileSize}
            FOR SHARE
            """)
    FileAssetPO findAsset(@Param("sha256") String sha256, @Param("fileSize") long fileSize);

    @Insert("""
            INSERT INTO file_asset (object_key, sha256, file_size, mime_type, status)
            VALUES (#{objectKey}, #{sha256}, #{fileSize}, #{mimeType}, 0)
            ON DUPLICATE KEY UPDATE id = id
            """)
    void reserveAsset(@Param("objectKey") String objectKey, @Param("sha256") String sha256,
                      @Param("fileSize") long fileSize, @Param("mimeType") String mimeType);

    @Insert("""
            INSERT INTO file_upload (user_id, asset_id, original_filename, session_id, status)
            VALUES (#{userId}, #{assetId}, #{originalFilename}, #{sessionId,jdbcType=CHAR}, 0)
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id")
    void insertDraft(NewUploadPO upload);

    @Select("""
            SELECT id, status, delete_time
            FROM file_upload
            WHERE session_id = #{sessionId} AND user_id = #{userId}
            """)
    CompletedUploadRow findCompletedUpload(@Param("sessionId") String sessionId, @Param("userId") long userId);
}
