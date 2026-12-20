package com.sentiexception.file.mapper;

import com.sentiexception.file.domain.query.StoredFile;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BusinessFileMapper {

    int bind(@Param("id") long id, @Param("userId") long userId);

    int release(@Param("uploadId") long uploadId);

    int deleteDraft(@Param("id") long id, @Param("userId") long userId);

    Optional<Integer> findStatus(@Param("id") long id, @Param("userId") long userId);

    Optional<StoredFile> findAttached(@Param("id") long id);

    Optional<StoredFile> findOwned(@Param("id") long id, @Param("userId") long userId);
}
