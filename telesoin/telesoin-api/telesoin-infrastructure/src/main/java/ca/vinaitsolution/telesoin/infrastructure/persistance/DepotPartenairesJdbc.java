package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.CompteDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Coordonnees;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.FicheDuPartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.Responsable;
import ca.vinaitsolution.telesoin.domain.partenaire.StatutDuPartenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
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
 * Adaptateur JDBC du répertoire des partenaires (critères 8.1 à 8.3, Liquibase 092, ADR-0047). Une fiche se tient
 * en versions, chacune avec ses territoires, services et responsables; rien ne se réécrit. Un rattachement de
 * compte reçoit son retrait une fois, sous condition — et la base, sur PostgreSQL, refuse toute autre réécriture.
 */
@Repository
public class DepotPartenairesJdbc implements DepotPartenaires {

    private static final String VERSIONS = "select v.identifiant, v.partenaire_id, v.numero, v.nom, v.type_valeur_id, "
            + "v.adresse, v.telephone, v.courriel, v.capacite, v.statut, v.motif_statut, v.auteur, v.inscrite_le "
            + "from partenaire_version v where v.etablissement = :etablissement ";
    private static final String COMPTES = "select identifiant, partenaire_id, compte, rattache_par, rattache_le, "
            + "retire_par, retire_le, motif_retrait from partenaire_compte where etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotPartenairesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void inscrire(Partenaire partenaire) {
        Partenaire.Version premiere = partenaire.versions().getFirst();
        jdbc.update("insert into partenaire (identifiant, etablissement, inscrit_par, inscrit_le) values (:id, "
                + ":etablissement, :par, :le)", new MapSqlParameterSource("id", partenaire.identifiant())
                .addValue("etablissement", partenaire.etablissement().code()).addValue("par", premiere.auteur())
                .addValue("le", InstantsEnBase.versBase(premiere.inscriteLe())));
        ecrireLaVersion(partenaire.identifiant(), partenaire.etablissement(), premiere);
    }

    @Override
    @Transactional
    public boolean ajouterUneVersion(UUID partenaire, Partenaire.Version version) {
        String etablissement = jdbc.queryForObject("select etablissement from partenaire where identifiant = :id",
                new MapSqlParameterSource("id", partenaire), String.class);
        return ecrireLaVersion(partenaire, new IdentifiantEtablissement(etablissement), version);
    }

    /** Écrit la version et ses lignes, sauf si une version de ce rang existe déjà : rien n'est alors écrit. */
    private boolean ecrireLaVersion(UUID partenaire, IdentifiantEtablissement etablissement, Partenaire.Version version) {
        UUID identifiant = UUID.randomUUID();
        FicheDuPartenaire fiche = version.fiche();
        int ecrites = jdbc.update("insert into partenaire_version (identifiant, partenaire_id, etablissement, numero, "
                + "nom, type_valeur_id, adresse, telephone, courriel, capacite, statut, motif_statut, auteur, "
                + "inscrite_le) select :id, :partenaire, :etablissement, :numero, :nom, :type, :adresse, :telephone, "
                + ":courriel, cast(:capacite as integer), :statut, :motif, :auteur, :le where not exists (select 1 from "
                + "partenaire_version where partenaire_id = :partenaire and numero = :numero)",
                new MapSqlParameterSource("id", identifiant)
                .addValue("partenaire", partenaire).addValue("etablissement", etablissement.code())
                .addValue("numero", version.numero()).addValue("nom", fiche.nom())
                .addValue("type", fiche.type().valeur()).addValue("adresse", fiche.coordonnees().adresse())
                .addValue("telephone", fiche.coordonnees().telephone())
                .addValue("courriel", fiche.coordonnees().courriel())
                .addValue("capacite", fiche.capacite().orElse(null)).addValue("statut", fiche.statut().name())
                .addValue("motif", fiche.motif()).addValue("auteur", version.auteur())
                .addValue("le", InstantsEnBase.versBase(version.inscriteLe())));
        if (ecrites == 0) {
            return false;
        }
        for (String territoire : fiche.territoires()) {
            jdbc.update("insert into partenaire_version_territoire (identifiant, version_id, etablissement, territoire) "
                    + "values (:id, :version, :etablissement, :territoire)", enfant(identifiant, etablissement)
                    .addValue("territoire", territoire));
        }
        for (IdentifiantValeur service : fiche.services()) {
            jdbc.update("insert into partenaire_version_service (identifiant, version_id, etablissement, "
                    + "service_valeur_id) values (:id, :version, :etablissement, :service)",
                    enfant(identifiant, etablissement).addValue("service", service.valeur()));
        }
        int rang = 1;
        for (Responsable responsable : fiche.responsables()) {
            jdbc.update("insert into partenaire_version_responsable (identifiant, version_id, etablissement, rang, nom, "
                    + "fonction, telephone, courriel) values (:id, :version, :etablissement, :rang, :nom, :fonction, "
                    + ":telephone, :courriel)", enfant(identifiant, etablissement).addValue("rang", rang++)
                    .addValue("nom", responsable.nom()).addValue("fonction", responsable.fonction())
                    .addValue("telephone", responsable.coordonnees().telephone())
                    .addValue("courriel", responsable.coordonnees().courriel()));
        }
        return true;
    }

    private static MapSqlParameterSource enfant(UUID version, IdentifiantEtablissement etablissement) {
        return new MapSqlParameterSource("id", UUID.randomUUID()).addValue("version", version)
                .addValue("etablissement", etablissement.code());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Partenaire> partenaire(ContexteAutorisation contexte, UUID identifiant) {
        return lire(contexte, "and v.partenaire_id = :partenaire ",
                parametres(contexte).addValue("partenaire", identifiant)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<Partenaire> partenaires(ContexteAutorisation contexte) {
        return lire(contexte, "", parametres(contexte));
    }

    /** Les partenaires dont au moins une version répond au filtre, chacun avec toutes ses versions. */
    private List<Partenaire> lire(ContexteAutorisation contexte, String filtre, MapSqlParameterSource parametres) {
        record Ligne(UUID version, UUID partenaire, int numero, String nom, UUID type, String adresse, String telephone,
                     String courriel, Integer capacite, String statut, String motif, String auteur,
                     java.time.Instant le) {
        }
        List<Ligne> lignes = jdbc.query(VERSIONS + filtre + "order by v.partenaire_id, v.numero", parametres,
                (ligne, rang) -> new Ligne(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "partenaire_id"), ligne.getInt("numero"), ligne.getString("nom"),
                        dialecte.lireUuid(ligne, "type_valeur_id"), ligne.getString("adresse"),
                        ligne.getString("telephone"), ligne.getString("courriel"),
                        (Integer) ligne.getObject("capacite"), ligne.getString("statut"), ligne.getString("motif_statut"),
                        ligne.getString("auteur"), InstantsEnBase.lire(ligne, "inscrite_le")));
        List<UUID> versions = lignes.stream().map(Ligne::version).toList();
        Map<UUID, Set<String>> territoires = parVersion("select version_id, territoire as valeur from "
                + "partenaire_version_territoire", contexte, versions, (ligne) -> ligne.getString("valeur"));
        Map<UUID, Set<IdentifiantValeur>> services = parVersion("select version_id, service_valeur_id as valeur from "
                + "partenaire_version_service", contexte, versions,
                (ligne) -> new IdentifiantValeur(dialecte.lireUuid(ligne, "valeur")));
        Map<UUID, List<Responsable>> responsables = responsables(contexte, versions);
        Map<UUID, List<Partenaire.Version>> parPartenaire = new LinkedHashMap<>();
        for (Ligne ligne : lignes) {
            FicheDuPartenaire fiche = new FicheDuPartenaire(ligne.nom(), new IdentifiantValeur(ligne.type()),
                    new Coordonnees(ligne.adresse(), ligne.telephone(), ligne.courriel()),
                    territoires.getOrDefault(ligne.version(), Set.of()), services.getOrDefault(ligne.version(), Set.of()),
                    Optional.ofNullable(ligne.capacite()), responsables.getOrDefault(ligne.version(), List.of()),
                    StatutDuPartenaire.valueOf(ligne.statut()), ligne.motif());
            parPartenaire.computeIfAbsent(ligne.partenaire(), cle -> new ArrayList<>())
                    .add(new Partenaire.Version(ligne.numero(), fiche, ligne.auteur(), ligne.le()));
        }
        return parPartenaire.entrySet().stream()
                .map(entree -> new Partenaire(entree.getKey(), contexte.etablissement(), entree.getValue())).toList();
    }

    @FunctionalInterface
    private interface Lecture<T> {
        T lire(ResultSet ligne) throws SQLException;
    }

    private <T> Map<UUID, Set<T>> parVersion(String requete, ContexteAutorisation contexte, Collection<UUID> versions,
                                             Lecture<T> lecture) {
        Map<UUID, Set<T>> resultat = new HashMap<>();
        jdbc.query(requete + " where etablissement = :etablissement and version_id in (:versions)",
                parametres(contexte).addValue("versions", ClauseInJamaisVide.ouAucune(versions)), ligne -> {
                    resultat.computeIfAbsent(dialecte.lireUuid(ligne, "version_id"), cle -> new java.util.HashSet<>())
                            .add(lecture.lire(ligne));
                });
        return resultat;
    }

    private Map<UUID, List<Responsable>> responsables(ContexteAutorisation contexte, Collection<UUID> versions) {
        Map<UUID, List<Responsable>> resultat = new HashMap<>();
        jdbc.query("select version_id, nom, fonction, telephone, courriel from partenaire_version_responsable "
                + "where etablissement = :etablissement and version_id in (:versions) order by version_id, rang",
                parametres(contexte).addValue("versions", ClauseInJamaisVide.ouAucune(versions)), ligne -> {
                    resultat.computeIfAbsent(dialecte.lireUuid(ligne, "version_id"), cle -> new ArrayList<>())
                            .add(new Responsable(ligne.getString("nom"), ligne.getString("fonction"),
                                    new Coordonnees(null, ligne.getString("telephone"), ligne.getString("courriel"))));
                });
        return resultat;
    }

    @Override
    @Transactional
    public void inscrireUneEntente(EntenteDePartenariat entente) {
        jdbc.update("insert into entente_partenaire (identifiant, partenaire_id, etablissement, reference, debut, fin, "
                + "inscrite_par, inscrite_le) values (:id, :partenaire, :etablissement, :reference, :debut, :fin, :par, "
                + ":le)", new MapSqlParameterSource("id", entente.identifiant())
                .addValue("partenaire", entente.partenaire()).addValue("etablissement", entente.etablissement().code())
                .addValue("reference", entente.reference()).addValue("debut", entente.debut())
                .addValue("fin", entente.fin().orElse(null)).addValue("par", entente.inscritePar())
                .addValue("le", InstantsEnBase.versBase(entente.inscriteLe())));
        for (IdentifiantValeur service : entente.services()) {
            jdbc.update("insert into entente_partenaire_service (identifiant, entente_id, etablissement, "
                    + "service_valeur_id) values (:id, :entente, :etablissement, :service)",
                    new MapSqlParameterSource("id", UUID.randomUUID()).addValue("entente", entente.identifiant())
                            .addValue("etablissement", entente.etablissement().code())
                            .addValue("service", service.valeur()));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<EntenteDePartenariat> ententes(ContexteAutorisation contexte, UUID partenaire) {
        Map<UUID, Set<IdentifiantValeur>> services = new HashMap<>();
        jdbc.query("select s.entente_id, s.service_valeur_id from entente_partenaire_service s join entente_partenaire e "
                + "on e.identifiant = s.entente_id where s.etablissement = :etablissement and e.partenaire_id = "
                + ":partenaire", parametres(contexte).addValue("partenaire", partenaire), ligne -> {
                    services.computeIfAbsent(dialecte.lireUuid(ligne, "entente_id"), cle -> new java.util.HashSet<>())
                            .add(new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")));
                });
        return jdbc.query("select identifiant, reference, debut, fin, inscrite_par, inscrite_le from entente_partenaire "
                + "where etablissement = :etablissement and partenaire_id = :partenaire order by debut desc, "
                + "inscrite_le desc", parametres(contexte).addValue("partenaire", partenaire), (ligne, rang) -> {
                    UUID identifiant = dialecte.lireUuid(ligne, "identifiant");
                    return new EntenteDePartenariat(identifiant, partenaire, contexte.etablissement(),
                            ligne.getString("reference"), services.getOrDefault(identifiant, Set.of()),
                            ligne.getObject("debut", java.time.LocalDate.class),
                            Optional.ofNullable(ligne.getObject("fin", java.time.LocalDate.class)),
                            ligne.getString("inscrite_par"), InstantsEnBase.lire(ligne, "inscrite_le"));
                });
    }

    @Override
    @Transactional
    public void rattacher(CompteDePartenaire compte) {
        jdbc.update("insert into partenaire_compte (identifiant, partenaire_id, etablissement, compte, rattache_par, "
                + "rattache_le) values (:id, :partenaire, :etablissement, :compte, :par, :le)",
                new MapSqlParameterSource("id", compte.identifiant()).addValue("partenaire", compte.partenaire())
                        .addValue("etablissement", compte.etablissement().code()).addValue("compte", compte.compte())
                        .addValue("par", compte.rattachePar())
                        .addValue("le", InstantsEnBase.versBase(compte.rattacheLe())));
    }

    @Override
    @Transactional
    public boolean retirer(CompteDePartenaire retire) {
        CompteDePartenaire.Retrait retrait = retire.retrait().orElseThrow();
        return jdbc.update("update partenaire_compte set retire_par = :par, retire_le = :le, motif_retrait = :motif "
                + "where identifiant = :id and etablissement = :etablissement and retire_par is null",
                new MapSqlParameterSource("id", retire.identifiant())
                        .addValue("etablissement", retire.etablissement().code()).addValue("par", retrait.par())
                        .addValue("le", InstantsEnBase.versBase(retrait.le())).addValue("motif", retrait.motif())) == 1;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CompteDePartenaire> comptes(ContexteAutorisation contexte, UUID partenaire) {
        return jdbc.query(COMPTES + "and partenaire_id = :partenaire order by rattache_le desc, identifiant",
                parametres(contexte).addValue("partenaire", partenaire), (ligne, rang) -> compte(contexte, ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CompteDePartenaire> rattachementActif(ContexteAutorisation contexte, String compte) {
        return jdbc.query(COMPTES + "and compte = :compte and retire_par is null order by rattache_le desc",
                parametres(contexte).addValue("compte", compte), (ligne, rang) -> compte(contexte, ligne))
                .stream().findFirst();
    }

    private CompteDePartenaire compte(ContexteAutorisation contexte, ResultSet ligne) throws SQLException {
        String retirePar = ligne.getString("retire_par");
        return new CompteDePartenaire(dialecte.lireUuid(ligne, "identifiant"),
                dialecte.lireUuid(ligne, "partenaire_id"), contexte.etablissement(), ligne.getString("compte"),
                ligne.getString("rattache_par"), InstantsEnBase.lire(ligne, "rattache_le"),
                retirePar == null ? Optional.empty() : Optional.of(new CompteDePartenaire.Retrait(retirePar,
                        InstantsEnBase.lire(ligne, "retire_le"), ligne.getString("motif_retrait"))));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code());
    }
}
