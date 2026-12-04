package ca.vinaitsolution.telesoin.infrastructure.web;

import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.Parameters;
import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.ArraySchema;
import io.swagger.v3.oas.annotations.media.Schema;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Décrit au contrat OpenAPI les paramètres d'adresse d'une demande de rapport.
 *
 * <p>{@link RapportController.Demande} est lue nommément depuis la requête, sans liaison implicite (CVE-2026-59282;
 * registre C-2026-007) : la méthode ne déclare donc plus d'argument d'où springdoc déduirait ces paramètres. Les
 * déclarer ici garde le contrat aussi précis qu'avant, et en un seul endroit pour les trois opérations.
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Parameters({
        @Parameter(name = "debut", in = ParameterIn.QUERY, description = "Début de la période (instant ISO-8601); "
                + "avec « fin », l'emporte sur « jours ».", schema = @Schema(type = "string", format = "date-time")),
        @Parameter(name = "fin", in = ParameterIn.QUERY, description = "Fin de la période (instant ISO-8601).",
                schema = @Schema(type = "string", format = "date-time")),
        @Parameter(name = "jours", in = ParameterIn.QUERY, description = "Période glissante en jours, à défaut de "
                + "bornes; trente par défaut.", schema = @Schema(type = "integer", format = "int32")),
        @Parameter(name = "territoire", in = ParameterIn.QUERY, description = "Territoire à retenir.",
                schema = @Schema(type = "string")),
        @Parameter(name = "filtre", in = ParameterIn.QUERY, description = "Filtre colonne:OPERATEUR:valeur, répétable.",
                array = @ArraySchema(schema = @Schema(type = "string"))),
        @Parameter(name = "tri", in = ParameterIn.QUERY, description = "Colonne de tri.",
                schema = @Schema(type = "string")),
        @Parameter(name = "sens", in = ParameterIn.QUERY, description = "Sens du tri.",
                schema = @Schema(type = "string", allowableValues = {"CROISSANT", "DECROISSANT"}))
})
@interface ParametresDUneDemandeDeRapport {
}
