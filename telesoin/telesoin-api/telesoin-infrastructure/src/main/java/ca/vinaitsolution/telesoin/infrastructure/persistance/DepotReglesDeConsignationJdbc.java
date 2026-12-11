package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.DepotReglesDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.exercice.RegleDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des règles de consignation (critères 4.1 et 4.7, Liquibase 085), en ajout seul — la base
 * le garantit par déclencheur sous PostgreSQL. Définir une règle ajoute une définition; la plus récente
 * de chaque type d'information fait foi.
 */
@Repository
public class DepotReglesDeConsignationJdbc implements DepotReglesDeConsignation {

    private static final String EN_VIGUEUR = "select r.* from regle_de_consignation r where r.etablissement = "
            + ":etablissement and not exists (select 1 from regle_de_consignation plus_recente "
            + "where plus_recente.etablissement = r.etablissement and plus_recente.nature = r.nature "
            + "and plus_recente.reference = r.reference and plus_recente.definie_a > r.definie_a)";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotReglesDeConsignationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void definir(RegleDeConsignation regle) {
        UUID identifiant = UUID.randomUUID();
        // Seule une règle définie par l'établissement s'enregistre : la règle par défaut n'a pas de signature.
        SignatureDeVersion signature = regle.definition().orElseThrow();
        jdbc.update("insert into regle_de_consignation (identifiant, etablissement, nature, reference, "
                        + "motif_correction_exige, definie_par, definie_a) values (:identifiant, :etablissement, "
                        + ":nature, :reference, :motif, :par, :le)",
                new MapSqlParameterSource("identifiant", identifiant)
                        .addValue("etablissement", regle.etablissement().code())
                        .addValue("nature", regle.nature().name())
                        .addValue("reference", regle.reference())
                        .addValue("motif", regle.motifDeCorrectionExige())
                        .addValue("par", signature.par())
                        .addValue("le", InstantsEnBase.versBase(signature.le())));
        for (IdentifiantValeur champ : regle.champsAutorises()) {
            jdbc.update("insert into regle_de_consignation_champ (regle_id, etablissement, champ_valeur_id) "
                            + "values (:regle, :etablissement, :champ)",
                    new MapSqlParameterSource("regle", identifiant)
                            .addValue("etablissement", regle.etablissement().code())
                            .addValue("champ", champ.valeur()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement, NatureDeConsignation nature,
                                                   String reference) {
        return lire(EN_VIGUEUR + " and r.nature = :nature and r.reference = :reference",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("nature", nature.name())
                        .addValue("reference", reference)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<RegleDeConsignation> enVigueur(IdentifiantEtablissement etablissement) {
        return lire(EN_VIGUEUR, new MapSqlParameterSource("etablissement", etablissement.code()));
    }

    private List<RegleDeConsignation> lire(String requete, MapSqlParameterSource parametres) {
        Map<UUID, LigneDeRegle> lignes = new LinkedHashMap<>();
        jdbc.query(requete + " order by r.nature, r.reference", parametres, ligne -> {
            lignes.put(dialecte.lireUuid(ligne, "identifiant"), new LigneDeRegle(
                    new IdentifiantEtablissement(ligne.getString("etablissement")),
                    NatureDeConsignation.valueOf(ligne.getString("nature")), ligne.getString("reference"),
                    ligne.getBoolean("motif_correction_exige"),
                    new SignatureDeVersion(ligne.getString("definie_par"), InstantsEnBase.lire(ligne, "definie_a"))));
        });
        Map<UUID, Set<IdentifiantValeur>> champs = new HashMap<>();
        if (!lignes.isEmpty()) {
            jdbc.query("select regle_id, champ_valeur_id from regle_de_consignation_champ where regle_id in (:regles)",
                    new MapSqlParameterSource("regles", lignes.keySet()), ligne -> {
                        champs.computeIfAbsent(dialecte.lireUuid(ligne, "regle_id"), cle -> new HashSet<>())
                                .add(new IdentifiantValeur(dialecte.lireUuid(ligne, "champ_valeur_id")));
                    });
        }
        List<RegleDeConsignation> regles = new ArrayList<>();
        lignes.forEach((identifiant, ligne) -> regles.add(new RegleDeConsignation(ligne.etablissement(), ligne.nature(),
                ligne.reference(), champs.getOrDefault(identifiant, Set.of()), ligne.motifExige(),
                Optional.of(ligne.signature()))));
        return regles;
    }

    private record LigneDeRegle(IdentifiantEtablissement etablissement, NatureDeConsignation nature, String reference,
                                boolean motifExige, SignatureDeVersion signature) {
    }
}
