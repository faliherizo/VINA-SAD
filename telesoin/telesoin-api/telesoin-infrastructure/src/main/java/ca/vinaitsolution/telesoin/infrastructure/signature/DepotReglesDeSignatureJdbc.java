package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de signature versionnées et datées (Liquibase 087, ADR-0041), en ajout seul : la clé
 * (établissement, type, rang) refuse deux publications concurrentes au même rang.
 */
@Repository
public class DepotReglesDeSignatureJdbc implements DepotReglesDeSignature {

    private final JdbcClient jdbc;

    public DepotReglesDeSignatureJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void publier(RegleDeSignature regle) {
        try {
            jdbc.sql("insert into regle_de_signature (identifiant, etablissement, type_document, version, "
                            + "en_vigueur_le, signature_requise, role_cosignataire, role_approbateur, publiee_par, "
                            + "publiee_le, motif) values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(regle.identifiant(), regle.etablissement().code(), regle.type().code(), regle.version(),
                            regle.enVigueurLe(), regle.exigences().signatureRequise(),
                            regle.exigences().roleCosignataire().orElse(null),
                            regle.exigences().roleApprobateur().orElse(null), regle.publication().par(),
                            LocalDateTime.ofInstant(regle.publication().le(), ZoneOffset.UTC),
                            regle.publication().motif())
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("Une autre version de cette règle vient d'être publiée : relisez-la.");
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type) {
        return ReglesDeSignature.de(etablissement, type, jdbc.sql("select identifiant, version, en_vigueur_le, "
                        + "signature_requise, role_cosignataire, role_approbateur, publiee_par, publiee_le, motif "
                        + "from regle_de_signature where etablissement = ? and type_document = ? order by version")
                .params(etablissement.code(), type.code())
                .query((ligne, rang) -> new RegleDeSignature(ligne.getObject("identifiant", UUID.class), etablissement,
                        type, ligne.getInt("version"), ligne.getObject("en_vigueur_le", LocalDate.class),
                        new ExigencesDeSignature(ligne.getBoolean("signature_requise"),
                                Optional.ofNullable(ligne.getString("role_cosignataire")),
                                Optional.ofNullable(ligne.getString("role_approbateur"))),
                        new RegleDeSignature.Publication(ligne.getString("publiee_par"),
                                ligne.getObject("publiee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                                ligne.getString("motif"))))
                .list());
    }
}
