package ru.ik.flowmanager.mapper;

import org.mapstruct.Mapper;
import ru.ik.flowmanager.dto.FileResponse;
import ru.ik.flowmanager.dto.FileStatusResponse;
import ru.ik.flowmanager.entity.FileConversionTask;

@Mapper(componentModel = "spring")
public interface FileMapper {

    FileResponse toDto(FileConversionTask fileConversionTask);

    FileStatusResponse toStatusDto(FileConversionTask fileConversionTask);
}
