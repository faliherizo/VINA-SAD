package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.demande.ChangementDePriorite;
import ca.vinaitsolution.telesoin.domain.demande.DepotListesDAttente;
import ca.vinaitsolution.telesoin.domain.demande.InscriptionEnListeDAttente;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des listes d'attente par service (critère 2.5, Liquibase 076). L'inscription porte sa
 * priorité courante et sa sortie; l'historique des priorités ne reçoit que des lignes nouvelles, et la
 * base, sur PostgreSQL, refuse toute autre écriture.
 */
@Repository
public class DepotListesDAttenteJdbc implements DepotListesDAttente {

    private static final String COLONNES = "select i.identifiant, i.demande_id, i.usager_id, i.service_valeur_id, "
            + "i.equipe_id, i.priorite_valeur_id, i.inscrite_a, i.inscrite_par, i.sortie_a, i.sortie_par, "
            + "i.motif_sortie from liste_attente_inscription i ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotListesDAttenteJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void enregistrer(InscriptionEnListeDAttente inscription) {
        InscriptionEnListeDAttente.Fiche fiche = inscription.fiche();
        Optional<InscriptionEnListeDAttente.Sortie> sortie = inscription.sortie();
        MapSqlParameterSource valeurs = new MapSqlParameterSource("identifiant", fiche.identifiant())
                .addValue("etablissement", fiche.etablissement().code())
                .addValue("demande", fiche.demande()).addValue("usager", fiche.usager().valeur())
                .addValue("service", fiche.service().valeur()).addValue("equipe", fiche.equipe().valeur())
                .addValue("priorite", inscription.priorite().valeur())
                .addValue("inscriteA", InstantsEnBase.versBase(fiche.inscriteA()))
                .addValue("inscritePar", fiche.inscritePar())
                .addValue("sortieA", sortie.map(s -> InstantsEnBase.versBase(s.le())).orElse(null), Types.TIMESTAMP)
                .addValue("sortiePar", sortie.map(InscriptionEnListeDAttente.Sortie::par).orElse(null))
                .addValue("motifSortie", sortie.map(InscriptionEnListeDAttente.Sortie::motif).orElse(null));
        int modifiees = jdbc.update("update liste_attente_inscription set priorite_valeur_id = :priorite, "
                + "sortie_a = :sortieA, sortie_par = :sortiePar, motif_sortie = :motifSortie "
                + "where identifiant = :identifiant and etablissement = :etablissement", valeurs);
        if (modifiees == 0) {
            jdbc.update("insert into liste_attente_inscription (identifiant, demande_id, etablissement, usager_id, "
                    + "service_valeur_id, equipe_id, priorite_valeur_id, inscrite_a, inscrite_par, sortie_a, sortie_par, "
                    + "motif_sortie) values (:identifiant, :demande, :etablissement, :usager, :service, :equipe, "
                    + ":priorite, :inscriteA, :inscritePar, :sortieA, :sortiePar, :motifSortie)", valeurs);
        }
        ajouterLesChangementsNouveaux(inscription);
    }

    private void ajouterLesChangementsNouveaux(InscriptionEnListeDAttente inscription) {
        MapSqlParameterSource cle = new MapSqlParameterSource("inscription", inscription.identifiant());
        Set<UUID> deja = new HashSet<>(jdbc.query(
                "select identifiant from liste_attente_priorite where inscription_id = :inscription", cle,
                        (ligne, rang) -> dialecte.lireUuid(ligne, "identifiant")));
        Integer dernier = jdbc.queryForObject("select coalesce(max(rang), 0) from liste_attente_priorite "
                + "where inscription_id = :inscription", cle, Integer.class);
        int rang = dernier == null ? 0 : dernier;
        for (ChangementDePriorite changement : inscription.nouveauxChangements()) {
            if (deja.add(changement.identifiant())) {
                rang++;
                jdbc.update("insert into liste_attente_priorite (identifiant, inscription_id, rang, etablissement, "
                        + "usager_id, avant_valeur_id, apres_valeur_id, auteur, survenu_a, motif) values (:identifiant, "
                        + ":inscription, :rang, :etablissement, :usager, :avant, :apres, :auteur, :survenuA, :motif)",
                        new MapSqlParameterSource("identifiant", changement.identifiant())
                                .addValue("inscription", inscription.identifiant()).addValue("rang", rang)
                                .addValue("etablissement", inscription.fiche().etablissement().code())
                                .addValue("usager", inscription.fiche().usager().valeur())
                                .addValue("avant", dialecte.versBase(Optional.ofNullable(changement.avant()).map(IdentifiantValeur::valeur)
                                        .orElse(null)), dialecte.typeUuid())
                                .addValue("apres", changement.apres().valeur()).addValue("auteur", changement.auteur())
                                .addValue("survenuA", InstantsEnBase.versBase(changement.survenuA()))
                                .addValue("motif", changement.motif()));
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InscriptionEnListeDAttente> inscription(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(COLONNES + "where i.etablissement = :etablissement and i.identifiant = :identifiant",
                parametres(contexte).addValue("identifiant", identifiant), lecture(contexte.etablissement()))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<InscriptionEnListeDAttente> activeDe(ContexteAutorisation contexte, UUID demande) {
        return jdbc.query(COLONNES + "where i.etablissement = :etablissement and i.demande_id = :demande "
                + "and i.sortie_a is null", parametres(contexte).addValue("demande", demande),
                lecture(contexte.etablissement())).stream().findFirst();
    }

    /** Rangée par rang de priorité — lu de son attribut —, puis par ancienneté d'inscription. */
    @Override
    @Transactional(readOnly = true)
    public Page<InscriptionEnListeDAttente> liste(ContexteAutorisation contexte, IdentifiantValeur service,
                                                  PorteeDeLecture portee, Pagination pagination) {
        String filtre = "where i.etablissement = :etablissement and i.service_valeur_id = :service "
                + "and i.sortie_a is null and (:tous = :oui or i.equipe_id in (:equipes)) ";
        MapSqlParameterSource parametres = parametres(contexte).addValue("service", service.valeur())
                .addValue("tous", !portee.limiteeAuxEquipes()).addValue("oui", true)
                .addValue("equipes", DepotDemandesJdbc.ouAucune(portee.equipes().stream()
                        .map(IdentifiantEquipe::valeur).toList()))
                .addValue("taille", pagination.taillePage()).addValue("decalage", pagination.decalage());
        Long total = jdbc.queryForObject("select count(*) from liste_attente_inscription i " + filtre, parametres,
                Long.class);
        List<InscriptionEnListeDAttente> inscriptions = jdbc.query(COLONNES + filtre
                + "order by coalesce((select cast(a.valeur as integer) from attribut_referentiel a where a.valeur_id = "
                + "i.priorite_valeur_id and a.cle = '" + ReferentielsDesDemandes.RANG + "'), 99), i.inscrite_a, "
                + "i.identifiant "
                + dialecte.paginer(":taille", ":decalage"), parametres, lecture(contexte.etablissement()));
        return Page.de(inscriptions, pagination, total == null ? 0 : total);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDePriorite> historique(ContexteAutorisation contexte, UUID inscription) {
        return jdbc.query("select identifiant, avant_valeur_id, apres_valeur_id, auteur, survenu_a, motif from "
                + "liste_attente_priorite where etablissement = :etablissement and inscription_id = :inscription "
                + "order by rang", parametres(contexte).addValue("inscription", inscription),
                (ligne, rang) -> new ChangementDePriorite(dialecte.lireUuid(ligne, "identifiant"),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "avant_valeur_id")).map(IdentifiantValeur::new)
                                .orElse(null),
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "apres_valeur_id")), ligne.getString("auteur"),
                        InstantsEnBase.lire(ligne, "survenu_a"), ligne.getString("motif")));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code());
    }

    private RowMapper<InscriptionEnListeDAttente> lecture(IdentifiantEtablissement etablissement) {
        return (ligne, rang) -> InscriptionEnListeDAttente.reconstituer(new InscriptionEnListeDAttente.Fiche(
                dialecte.lireUuid(ligne, "identifiant"), dialecte.lireUuid(ligne, "demande_id"), etablissement,
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                new IdentifiantValeur(dialecte.lireUuid(ligne, "service_valeur_id")),
                new IdentifiantEquipe(dialecte.lireUuid(ligne, "equipe_id")), InstantsEnBase.lire(ligne, "inscrite_a"),
                ligne.getString("inscrite_par")), new IdentifiantValeur(dialecte.lireUuid(ligne, "priorite_valeur_id")),
                sortie(ligne));
    }

    private static InscriptionEnListeDAttente.Sortie sortie(ResultSet ligne) throws SQLException {
        Instant le = InstantsEnBase.lireFacultatif(ligne, "sortie_a");
        return le == null ? null
                : new InscriptionEnListeDAttente.Sortie(ligne.getString("sortie_par"), le, ligne.getString("motif_sortie"));
    }
}
