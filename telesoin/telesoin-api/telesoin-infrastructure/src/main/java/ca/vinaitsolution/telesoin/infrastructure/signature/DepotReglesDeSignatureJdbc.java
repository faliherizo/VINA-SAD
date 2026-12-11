package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.Declinaison;
import ca.vinaitsolution.telesoin.domain.signature.EtapeDuCircuit;
import ca.vinaitsolution.telesoin.domain.signature.ExigencesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.RegleDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.ReglesDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.TypeDeDocument;
import ca.vinaitsolution.telesoin.domain.signature.DepotReglesDeSignature;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Règles de signature versionnées et datées — la matrice des signatures — (Liquibase 087 et 212, ADR-0041,
 * ADR-0173), en ajout seul : la clé (établissement, type, déclinaison, rang) refuse deux publications concurrentes au
 * même rang. Les étapes du circuit s'écrivent dans la même transaction que leur version.
 */
@Repository
public class DepotReglesDeSignatureJdbc implements DepotReglesDeSignature {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotReglesDeSignatureJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void publier(RegleDeSignature regle) {
        try {
            jdbc.sql("insert into regle_de_signature (identifiant, etablissement, type_document, declinaison, version, "
                            + "en_vigueur_le, signature_requise, publiee_par, publiee_le, motif) "
                            + "values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(regle.identifiant(), regle.etablissement().code(), regle.type().code(),
                            regle.declinaison().code(), regle.version(), regle.enVigueurLe(),
                            regle.exigences().signatureRequise(), regle.publication().par(),
                            LocalDateTime.ofInstant(regle.publication().le(), ZoneOffset.UTC),
                            regle.publication().motif())
                    .update();
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.signature.circuit.publication-concurrente",
                    "Une autre version de cette règle vient d'être publiée : relisez-la.");
        }
        for (EtapeDuCircuit etape : regle.exigences().etapes()) {
            jdbc.sql("insert into etape_de_regle_de_signature (regle, etablissement, " + EtapesDuCircuitJdbc.COLONNES
                            + ") values (?, ?, ?, ?, ?, ?, ?)")
                    .params(regle.identifiant(), regle.etablissement().code(), etape.rang(), etape.nature().name(),
                            etape.groupe().nature().name(), etape.groupe().code(), etape.signaturesRequises())
                    .update();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReglesDeSignature regles(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                    Declinaison declinaison) {
        Map<UUID, List<EtapeDuCircuit>> etapes = etapes(etablissement, type, declinaison);
        return ReglesDeSignature.de(etablissement, type, declinaison, jdbc.sql("select identifiant, version, "
                        + "en_vigueur_le, signature_requise, publiee_par, publiee_le, motif from regle_de_signature "
                        + "where etablissement = ? and type_document = ? and declinaison = ? order by version")
                .params(etablissement.code(), type.code(), declinaison.code())
                .query((ligne, rang) -> {
                    UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
                    return new RegleDeSignature(identifiant, etablissement, type, declinaison, ligne.getInt("version"),
                            ligne.getObject("en_vigueur_le", LocalDate.class),
                            new ExigencesDeSignature(ligne.getBoolean("signature_requise"),
                                    etapes.getOrDefault(identifiant, List.of())),
                            new RegleDeSignature.Publication(ligne.getString("publiee_par"),
                                    ligne.getObject("publiee_le", LocalDateTime.class).toInstant(ZoneOffset.UTC),
                                    ligne.getString("motif")));
                })
                .list());
    }

    private Map<UUID, List<EtapeDuCircuit>> etapes(IdentifiantEtablissement etablissement, TypeDeDocument type,
                                                   Declinaison declinaison) {
        Map<UUID, List<EtapeDuCircuit>> parRegle = new HashMap<>();
        jdbc.sql("select e.regle, e.rang, e.nature, e.groupe_nature, e.groupe, e.signatures_requises "
                        + "from etape_de_regle_de_signature e join regle_de_signature r on r.identifiant = e.regle "
                        + "where r.etablissement = ? and r.type_document = ? and r.declinaison = ? "
                        + "order by e.regle, e.rang")
                .params(etablissement.code(), type.code(), declinaison.code())
                .query((ResultSet ligne) -> {
                    parRegle.computeIfAbsent(dialecte.lireUuid(ligne, "regle"), regle -> new ArrayList<>())
                            .add(EtapesDuCircuitJdbc.lire(ligne, 0));
                });
        return parRegle;
    }
}
