package ru.saschoolsport.catalog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.saschoolsport.catalog.entity.ModelFile;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ModelFileRepository extends JpaRepository<ModelFile, UUID> {

    @Query("""
            select file from ModelFile file
            join fetch file.model
            where file.model.id in :modelIds
            order by file.id
            """)
    List<ModelFile> findByModelIdIn(@Param("modelIds") Collection<UUID> modelIds);
}
