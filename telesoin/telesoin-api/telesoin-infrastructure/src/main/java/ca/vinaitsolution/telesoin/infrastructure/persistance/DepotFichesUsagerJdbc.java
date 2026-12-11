package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import ca.vinaitsolution.telesoin.domain.usager.PersonneRessource;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des fiches SAD des usagers (critères 3.2 et 3.3, Liquibase 073).
 *
 * <p>Une révision s'écrit d'un bloc, dans une transaction : la fiche sous condition de sa version
 * (verrou optimiste), ses listes remplacées, et la modification ajoutée à l'historique. Les listes se
 * remplacent en entier — adresses, personnes, identifiants n'ont pas d'identité propre hors de la
 * fiche — et leur état précédent reste lisible, en clair, à l'historique.
 *
 * <p>La recherche se compose de fragments SQL <strong>constants</strong>, retenus selon les critères
 * donnés; aucune saisie n'entre dans le texte de la requête, toutes passent en paramètres.
 */
@Repository
public class DepotFichesUsagerJdbc implements DepotFichesUsager {

    private static final String MODIFIEE_ENTRE_TEMPS = "La fiche a été modifiée par quelqu'un d'autre depuis son "
            + "ouverture : rechargez-la avant d'enregistrer.";

    private final NamedParameterJdbcTemplate jdbc;
    private final DepotHistoriqueDeLaFicheJdbc historique;
    private final DialecteSql dialecte;

    public DepotFichesUsagerJdbc(NamedParameterJdbcTemplate jdbc, DepotHistoriqueDeLaFicheJdbc historique,
            DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.historique = historique;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<FicheUsager> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return deCes(contexte, List.of(usager)).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<FicheUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers) {
        if (usagers.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("usagers", usagers.stream().map(IdentifiantUsager::valeur).toList());
        Map<UUID, List<AdresseDeLUsager>> adresses = parUsager(parametres, "select * from fiche_usager_adresse "
                + "where etablissement = :etablissement and usager_id in (:usagers) order by rang",
                this::adresse);
        Map<UUID, List<PersonneRessource>> personnes = parUsager(parametres, "select * from "
                + "fiche_usager_personne_ressource where etablissement = :etablissement and usager_id in (:usagers) "
                + "order by rang", this::personne);
        Map<UUID, List<IdentifiantSource>> identifiants = parUsager(parametres, "select * from "
                + "fiche_usager_identifiant_source where etablissement = :etablissement and usager_id in (:usagers) "
                + "order by rang", this::identifiant);
        return jdbc.query("select * from fiche_usager where etablissement = :etablissement and usager_id in (:usagers)",
                parametres, (ligne, rang) -> {
                    UUID usager = dialecte.lireUuid(ligne, "usager_id");
                    return new FicheUsager(new IdentifiantUsager(usager), contexte.etablissement(),
                            ligne.getInt("version"), new ContenuDeLaFiche(
                                    Optional.ofNullable(ligne.getString("numero_dossier")),
                                    valeur(ligne, "langue_valeur_id"), Optional.ofNullable(ligne.getString("preferences")),
                                    adresses.getOrDefault(usager, List.of()), personnes.getOrDefault(usager, List.of()),
                                    identifiants.getOrDefault(usager, List.of())));
                });
    }

    @Override
    @Transactional
    public void enregistrer(FicheUsager.Revision revision) {
        FicheUsager fiche = revision.fiche();
        MapSqlParameterSource parametres = parametresDeLaFiche(fiche);
        if (fiche.version() == 1) {
            creer(parametres);
        } else if (jdbc.update("update fiche_usager set version = :version, numero_dossier = :numero, langue_valeur_id "
                + "= :langue, preferences = :preferences where usager_id = :usager and etablissement = :etablissement "
                + "and version = :precedente", parametres) == 0) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.fiche-modifiee-entre-temps",
                    "La fiche a été modifiée par quelqu'un d'autre depuis son ouverture : rechargez-la avant "
                            + "d'enregistrer.");
        }
        remplacerLesListes(fiche, parametres);
        historique.ajouter(revision.modification());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IdentifiantUsager> porteurDuNumeroDeDossier(ContexteAutorisation contexte, String numeroDeDossier) {
        return premier(jdbc.query("select usager_id from fiche_usager where etablissement = :etablissement "
                + "and numero_dossier = :numero", new MapSqlParameterSource("etablissement",
                contexte.etablissement().code()).addValue("numero", numeroDeDossier),
                        (ligne, rang) -> dialecte.lireUuid(ligne, "usager_id")));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<IdentifiantUsager> porteurDeLIdentifiant(ContexteAutorisation contexte,
                                                             IdentifiantSource identifiant) {
        return premier(jdbc.query("select usager_id from fiche_usager_identifiant_source where etablissement = "
                + ":etablissement and systeme_valeur_id = :systeme and valeur = :valeur",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("systeme", identifiant.systeme().valeur()).addValue("valeur", identifiant.valeur()),
                (ligne, rang) -> dialecte.lireUuid(ligne, "usager_id")));
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IdentifiantUsager> rechercher(ContexteAutorisation contexte, CriteresDeRecherche criteres,
                                              Pagination pagination) {
        RechercheDUsagers recherche = RechercheDUsagers.selon(contexte.etablissement(), criteres);
        Long total = jdbc.queryForObject("select count(*) " + recherche.clauses(), recherche.parametres(), Long.class);
        List<IdentifiantUsager> page = jdbc.query("select u.identifiant " + recherche.clauses()
                        + " order by u.nom, u.prenom, u.identifiant " + dialecte.paginer(":taille", ":decalage"),
                new MapSqlParameterSource(recherche.parametres().getValues()).addValue("taille", pagination.taillePage())
                        .addValue("decalage", pagination.decalage()),
                                (ligne, rang) -> dialecte.lireUuid(ligne, "identifiant"))
                .stream().map(IdentifiantUsager::new).toList();
        return new Page<>(page, pagination.numeroPage(), pagination.taillePage(), total == null ? 0 : total);
    }

    // ------------------------------------------------------------------------------ Écriture

    private void creer(MapSqlParameterSource parametres) {
        try {
            jdbc.update("insert into fiche_usager (usager_id, etablissement, version, numero_dossier, langue_valeur_id, "
                    + "preferences) values (:usager, :etablissement, :version, :numero, :langue, :preferences)",
                    parametres);
        } catch (DuplicateKeyException concurrente) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.fiche-modifiee-entre-temps",
                    "La fiche a été modifiée par quelqu'un d'autre depuis son ouverture : rechargez-la avant "
                            + "d'enregistrer.");
        }
    }

    private void remplacerLesListes(FicheUsager fiche, MapSqlParameterSource parametres) {
        for (String table : List.of("fiche_usager_adresse", "fiche_usager_personne_ressource",
                "fiche_usager_identifiant_source")) {
            jdbc.update("delete from " + table + " where usager_id = :usager and etablissement = :etablissement",
                    parametres);
        }
        ContenuDeLaFiche contenu = fiche.contenu();
        for (int rang = 0; rang < contenu.adresses().size(); rang++) {
            AdresseDeLUsager adresse = contenu.adresses().get(rang);
            jdbc.update("insert into fiche_usager_adresse (usager_id, etablissement, rang, type_valeur_id, "
                    + "adresse_civique, complement, municipalite, province, code_postal, lieu_de_prestation, indications) "
                    + "values (:usager, :etablissement, :rang, :type, :civique, :complement, :municipalite, :province, "
                    + ":codePostal, :prestation, :indications)", ligne(parametres, rang)
                    .addValue("type", adresse.type().valeur()).addValue("civique", adresse.adresseCivique())
                    .addValue("complement", adresse.complement().orElse(null), Types.VARCHAR)
                    .addValue("municipalite", adresse.municipalite())
                    .addValue("province", adresse.province().orElse(null), Types.VARCHAR)
                    .addValue("codePostal", adresse.codePostal().orElse(null), Types.VARCHAR)
                    .addValue("prestation", adresse.lieuDePrestation())
                    .addValue("indications", adresse.indications().orElse(null), Types.VARCHAR));
        }
        for (int rang = 0; rang < contenu.personnesRessources().size(); rang++) {
            PersonneRessource personne = contenu.personnesRessources().get(rang);
            jdbc.update("insert into fiche_usager_personne_ressource (usager_id, etablissement, rang, nom, lien_valeur_id, "
                    + "role_valeur_id, telephone, courriel) values (:usager, :etablissement, :rang, :nom, :lien, :role, "
                    + ":telephone, :courriel)", ligne(parametres, rang).addValue("nom", personne.nom())
                    .addValue("lien", personne.lien().valeur()).addValue("role", personne.role().valeur())
                    .addValue("telephone", personne.telephone().orElse(null), Types.VARCHAR)
                    .addValue("courriel", personne.courriel().orElse(null), Types.VARCHAR));
        }
        for (int rang = 0; rang < contenu.identifiantsSources().size(); rang++) {
            IdentifiantSource identifiant = contenu.identifiantsSources().get(rang);
            jdbc.update("insert into fiche_usager_identifiant_source (usager_id, etablissement, rang, systeme_valeur_id, "
                    + "valeur) values (:usager, :etablissement, :rang, :systeme, :valeur)", ligne(parametres, rang)
                    .addValue("systeme", identifiant.systeme().valeur()).addValue("valeur", identifiant.valeur()));
        }
    }

    private MapSqlParameterSource parametresDeLaFiche(FicheUsager fiche) {
        ContenuDeLaFiche contenu = fiche.contenu();
        return new MapSqlParameterSource("usager", fiche.usager().valeur())
                .addValue("etablissement", fiche.etablissement().code())
                .addValue("version", fiche.version()).addValue("precedente", fiche.version() - 1)
                .addValue("numero", contenu.numeroDeDossier().orElse(null), Types.VARCHAR)
                .addValue("langue", dialecte.versBase(contenu.langue().map(IdentifiantValeur::valeur).orElse(null)), dialecte.typeUuid())
                .addValue("preferences", contenu.preferences().orElse(null), Types.VARCHAR);
    }

    private static MapSqlParameterSource ligne(MapSqlParameterSource fiche, int rang) {
        return new MapSqlParameterSource(fiche.getValues()).addValue("rang", rang + 1);
    }

    // ------------------------------------------------------------------------------- Lecture

    @FunctionalInterface
    private interface Lecture<T> {
        T lire(ResultSet ligne) throws SQLException;
    }

    private <T> Map<UUID, List<T>> parUsager(MapSqlParameterSource parametres, String requete, Lecture<T> lecture) {
        Map<UUID, List<T>> parUsager = new HashMap<>();
        jdbc.query(requete, parametres, ligne -> {
            parUsager.computeIfAbsent(dialecte.lireUuid(ligne, "usager_id"), cle -> new ArrayList<>())
                    .add(lecture.lire(ligne));
        });
        return parUsager;
    }

    private AdresseDeLUsager adresse(ResultSet ligne) throws SQLException {
        return new AdresseDeLUsager(new IdentifiantValeur(dialecte.lireUuid(ligne, "type_valeur_id")),
                ligne.getString("adresse_civique"), Optional.ofNullable(ligne.getString("complement")),
                ligne.getString("municipalite"), Optional.ofNullable(ligne.getString("province")),
                Optional.ofNullable(ligne.getString("code_postal")), ligne.getBoolean("lieu_de_prestation"),
                Optional.ofNullable(ligne.getString("indications")));
    }

    private PersonneRessource personne(ResultSet ligne) throws SQLException {
        return new PersonneRessource(ligne.getString("nom"),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "lien_valeur_id")),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "role_valeur_id")),
                Optional.ofNullable(ligne.getString("telephone")), Optional.ofNullable(ligne.getString("courriel")));
    }

    private IdentifiantSource identifiant(ResultSet ligne) throws SQLException {
        return new IdentifiantSource(new IdentifiantValeur(dialecte.lireUuid(ligne, "systeme_valeur_id")),
                ligne.getString("valeur"));
    }

    private Optional<IdentifiantValeur> valeur(ResultSet ligne, String colonne) throws SQLException {
        return Optional.ofNullable(dialecte.lireUuid(ligne, colonne)).map(IdentifiantValeur::new);
    }

    private static Optional<IdentifiantUsager> premier(List<UUID> trouves) {
        return trouves.stream().findFirst().map(IdentifiantUsager::new);
    }

    /**
     * La clause {@code from … where …} d'une recherche et ses paramètres. Chaque critère donné ajoute un
     * fragment constant; le nom, le prénom et l'adresse se cherchent par leur début, jokers échappés, sans égard aux
     * accents (US-601, {@link PliageDesAccents}).
     */
    record RechercheDUsagers(String clauses, MapSqlParameterSource parametres) {

        static RechercheDUsagers selon(IdentifiantEtablissement etablissement, CriteresDeRecherche criteres) {
            StringBuilder clauses = new StringBuilder("from usager u where u.etablissement = :etablissement");
            MapSqlParameterSource parametres = new MapSqlParameterSource("etablissement", etablissement.code());
            criteres.nom().ifPresent(nom -> {
                clauses.append(" and " + PliageDesAccents.colonne("u.nom") + " like :nom escape '\\'");
                parametres.addValue("nom", prefixe(PliageDesAccents.plier(nom)));
            });
            criteres.prenom().ifPresent(prenom -> {
                clauses.append(" and " + PliageDesAccents.colonne("u.prenom") + " like :prenom escape '\\'");
                parametres.addValue("prenom", prefixe(PliageDesAccents.plier(prenom)));
            });
            criteres.dateDeNaissance().ifPresent(date -> {
                clauses.append(" and u.date_naissance = :naissance");
                parametres.addValue("naissance", date);
            });
            criteres.nam().ifPresent(nam -> {
                clauses.append(" and u.nam = :nam");
                parametres.addValue("nam", nam);
            });
            criteres.numeroDeDossier().ifPresent(numero -> {
                clauses.append(" and exists (select 1 from fiche_usager f where f.usager_id = u.identifiant "
                        + "and f.etablissement = u.etablissement and f.numero_dossier = :dossier)");
                parametres.addValue("dossier", numero);
            });
            criteres.adresse().ifPresent(adresse -> {
                clauses.append(" and exists (select 1 from fiche_usager_adresse a where a.usager_id = u.identifiant "
                        + "and a.etablissement = u.etablissement and ("
                        + PliageDesAccents.colonne("a.adresse_civique") + " like :adresse escape '\\' "
                        + "or " + PliageDesAccents.colonne("a.municipalite") + " like :adresse escape '\\' "
                        + "or replace(a.code_postal, ' ', '') like :codePostal escape '\\'))");
                parametres.addValue("adresse", prefixe(PliageDesAccents.plier(adresse)))
                        .addValue("codePostal", prefixe(adresse.replace(" ", "").toUpperCase(Locale.ROOT)));
            });
            criteres.identifiantSource().ifPresent(valeur -> {
                clauses.append(" and exists (select 1 from fiche_usager_identifiant_source s where s.usager_id = "
                        + "u.identifiant and s.etablissement = u.etablissement and s.valeur = :source)");
                parametres.addValue("source", valeur);
            });
            return new RechercheDUsagers(clauses.toString(), parametres);
        }

        private static String prefixe(String texte) {
            return texte.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        }
    }
}
