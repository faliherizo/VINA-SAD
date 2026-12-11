package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturation.DepotFactures;
import ca.vinaitsolution.telesoin.domain.facturation.DepotTarifs;
import ca.vinaitsolution.telesoin.domain.facturation.EcartDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.FactureDePrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.LigneDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.RapprochementDeFacture;
import ca.vinaitsolution.telesoin.domain.facturation.Tarif;
import ca.vinaitsolution.telesoin.domain.facturation.UniteDeTarif;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Tarifs, factures de prestataires, lignes et décisions (critère 9.1, ADR-0067, Liquibase 111 et 146), en ajout seul. */
@Repository
public class DepotFacturationJdbc implements DepotFactures, DepotTarifs {

    private static final String FACTURES = "select f.identifiant, f.etablissement, f.partenaire_id, f.numero, f.du, "
            + "f.au, f.recue_par, f.recue_le, f.format_id, d.issue, d.motif, d.par, d.le from facture_de_prestataire f "
            + "left join decision_sur_facture d on d.facture_id = f.identifiant where f.etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotFacturationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void ajouter(Tarif tarif) {
        jdbc.update("insert into tarif_d_entente (identifiant, etablissement, entente_id, service_valeur_id, unite, "
                        + "prix_en_cents, du, au, inscrit_par, inscrit_le) values (:tarif, :etablissement, :entente, "
                        + ":service, :unite, :prix, :du, :au, :par, :le)",
                new MapSqlParameterSource("tarif", tarif.identifiant())
                        .addValue("etablissement", tarif.etablissement().code()).addValue("entente", tarif.entente())
                        .addValue("service", tarif.service().valeur()).addValue("unite", tarif.unite().name())
                        .addValue("prix", tarif.prixEnCents()).addValue("du", tarif.du())
                        .addValue("au", tarif.au().orElse(null)).addValue("par", tarif.inscritPar())
                        .addValue("le", utc(tarif.inscritLe())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Tarif> duPartenaire(ContexteAutorisation contexte, UUID partenaire) {
        return jdbc.query("select t.* from tarif_d_entente t join entente_partenaire e on e.identifiant = t.entente_id "
                        + "where t.etablissement = :etablissement and e.partenaire_id = :partenaire order by t.du",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("partenaire", partenaire), (ligne, rang) -> new Tarif(
                        dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        dialecte.lireUuid(ligne, "entente_id"),
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                        UniteDeTarif.valueOf(ligne.getString("unite")), ligne.getLong("prix_en_cents"),
                        ligne.getObject("du", LocalDate.class), Optional.ofNullable(ligne.getObject("au",
                        LocalDate.class)), ligne.getString("inscrit_par"), instant(ligne, "inscrit_le")));
    }

    @Override
    @Transactional
    public void enregistrer(FactureDePrestataire facture) {
        jdbc.update("insert into facture_de_prestataire (identifiant, etablissement, partenaire_id, numero, du, au, "
                        + "recue_par, recue_le, format_id) values (:facture, :etablissement, :partenaire, :numero, :du, :au, "
                        + ":par, :le, :format)",
                new MapSqlParameterSource("facture", facture.identifiant())
                        .addValue("etablissement", facture.etablissement().code())
                        .addValue("partenaire", facture.partenaire()).addValue("numero", facture.numero())
                        .addValue("du", facture.du()).addValue("au", facture.au()).addValue("par", facture.recuePar())
                        .addValue("le", utc(facture.recueLe()))
                        .addValue("format", dialecte.versBase(facture.format().orElse(null)), dialecte.typeUuid()));
        jdbc.batchUpdate("insert into ligne_de_facture (facture_id, rang, etablissement, nam, jour, service, quantite, "
                        + "montant_en_cents, montant_attendu, ecarts, unite) values (:facture, :rang, :etablissement, :nam, "
                        + ":jour, :service, :quantite, :montant, :attendu, :ecarts, :unite)",
                facture.lignes().stream().map(rapprochee -> {
                    LigneDeFacture ligne = rapprochee.ligne();
                    return new MapSqlParameterSource("facture", facture.identifiant()).addValue("rang", ligne.rang())
                            .addValue("etablissement", facture.etablissement().code()).addValue("nam", ligne.nam())
                            .addValue("jour", ligne.jour()).addValue("service", ligne.codeDeService())
                            .addValue("quantite", ligne.quantite()).addValue("montant", ligne.montantEnCents())
                            .addValue("attendu", rapprochee.montantAttendu().orElse(null))
                            .addValue("ecarts", rapprochee.ecarts().stream().sorted().map(Enum::name)
                                    .collect(Collectors.joining(",")))
                            .addValue("unite", ligne.unite().map(Enum::name).orElse(null), Types.VARCHAR);
                }).toArray(MapSqlParameterSource[]::new));
    }

    @Override
    @Transactional
    public void decider(FactureDePrestataire decidee) {
        FactureDePrestataire.Decision decision = decidee.decision().orElseThrow();
        jdbc.update("insert into decision_sur_facture (facture_id, etablissement, issue, motif, par, le) values "
                        + "(:facture, :etablissement, :issue, :motif, :par, :le)",
                new MapSqlParameterSource("facture", decidee.identifiant())
                        .addValue("etablissement", decidee.etablissement().code())
                        .addValue("issue", decision.issue().name()).addValue("motif", decision.motif())
                        .addValue("par", decision.par()).addValue("le", utc(decision.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FactureDePrestataire> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, "and f.identifiant = :facture", new MapSqlParameterSource("facture", identifiant))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FactureDePrestataire> recentes(ContexteAutorisation contexte, Optional<UUID> partenaire, int limite) {
        MapSqlParameterSource parametres = new MapSqlParameterSource("limite", limite);
        String filtre = partenaire.map(qui -> {
            parametres.addValue("partenaire", qui);
            return "and f.partenaire_id = :partenaire ";
        }).orElse("");
        return lire(contexte, filtre + "order by f.recue_le desc, f.identifiant "
                + dialecte.limiter(":limite"), parametres);
    }

    private List<FactureDePrestataire> lire(ContexteAutorisation contexte, String filtre,
                                            MapSqlParameterSource parametres) {
        parametres.addValue("etablissement", contexte.etablissement().code());
        List<Entete> entetes = jdbc.query(FACTURES + filtre, parametres, this::entete);
        if (entetes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<RapprochementDeFacture.LigneRapprochee>> lignes = jdbc.query("select * from ligne_de_facture "
                        + "where facture_id in (:factures) order by facture_id, rang",
                new MapSqlParameterSource("factures", entetes.stream().map(Entete::identifiant).toList()),
                (ligne, rang) -> Map.entry(dialecte.lireUuid(ligne, "facture_id"), ligne(ligne)))
                .stream().collect(Collectors.groupingBy(Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return entetes.stream().map(entete -> new FactureDePrestataire(entete.identifiant(), entete.etablissement(),
                entete.partenaire(), entete.numero(), entete.du(), entete.au(), entete.recuePar(), entete.recueLe(),
                lignes.get(entete.identifiant()), entete.decision(), entete.format())).toList();
    }

    /** L'en-tête d'une facture, lu avant ses lignes. */
    private record Entete(UUID identifiant, IdentifiantEtablissement etablissement, UUID partenaire, String numero,
                          LocalDate du, LocalDate au, String recuePar, Instant recueLe,
                          Optional<FactureDePrestataire.Decision> decision, Optional<UUID> format) {
    }

    private Entete entete(ResultSet ligne, int rang) throws SQLException {
        String issue = ligne.getString("issue");
        Optional<FactureDePrestataire.Decision> decision = issue == null ? Optional.empty()
                : Optional.of(new FactureDePrestataire.Decision(FactureDePrestataire.Issue.valueOf(issue),
                        ligne.getString("motif"), ligne.getString("par"), instant(ligne, "le")));
        return new Entete(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                dialecte.lireUuid(ligne, "partenaire_id"), ligne.getString("numero"),
                ligne.getObject("du", LocalDate.class), ligne.getObject("au", LocalDate.class),
                ligne.getString("recue_par"), instant(ligne, "recue_le"), decision,
                Optional.ofNullable(dialecte.lireUuid(ligne, "format_id")));
    }

    private static RapprochementDeFacture.LigneRapprochee ligne(ResultSet ligne) throws SQLException {
        String ecarts = ligne.getString("ecarts");
        long attendu = ligne.getLong("montant_attendu");
        Optional<Long> montantAttendu = ligne.wasNull() ? Optional.empty() : Optional.of(attendu);
        return new RapprochementDeFacture.LigneRapprochee(new LigneDeFacture(ligne.getInt("rang"),
                ligne.getString("nam"), ligne.getObject("jour", LocalDate.class), ligne.getString("service"),
                ligne.getBigDecimal("quantite"), ligne.getLong("montant_en_cents"),
                Optional.ofNullable(ligne.getString("unite")).map(UniteDeTarif::valueOf)),
                ecarts.isEmpty() ? Set.of() : Arrays.stream(ecarts.split(",")).map(EcartDeFacture::valueOf)
                        .collect(Collectors.toSet()), montantAttendu);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
