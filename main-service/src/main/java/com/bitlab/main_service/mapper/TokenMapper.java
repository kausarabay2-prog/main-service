package com.bitlab.main_service.mapper;

import com.bitlab.main_service.dto.KeycloackTokenResponse;

import com.bitlab.main_service.dto.TokenResponseDto;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TokenMapper {

    TokenResponseDto toDto(KeycloackTokenResponse response);
}