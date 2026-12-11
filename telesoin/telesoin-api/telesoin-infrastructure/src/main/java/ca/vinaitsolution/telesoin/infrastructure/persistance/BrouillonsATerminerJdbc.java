package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC de la lecture « mes brouillons » (US-573, Q-E01-1; ADR-0181, note 6) : brouillons de notes
 * (Liquibase 100) et saisies de formulaires (Liquibase 079) en cours de l'auteur, dans l'établissement du contexte.
 *
 * <p>La jointure sur le registre fait deux choses : elle nomme l'usager, et elle écarte le brouillon d'un usager
 * retiré du registre de l'établissement. La portée d'équipe se traduit en clause, comme pour la file des synthèses :
 * l'usager doit avoir un épisode ouvert confié à une des équipes de la personne.
 */
@Repository
public class BrouillonsATerminerJdbc implements LectureDesBrouillonsATerminer {

    private static final String DANS_LA_PORTEE = "and (:tous = :oui or exists (select 1 from episode_suivi e "
            + "where e.usager_id = b.usager_id and e.etablissement = b.etablissement "
            + "and e.etat in ('ACTIF', 'SUSPENDU') and e.equipe_id in (:equipes))) ";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;
    private final String notes;
    private final String formulaires;

    public BrouillonsATerminerJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
        this.notes = notes(dialecte);
        this.formulaires = formulaires(dialecte);
    }

    private static String notes(DialecteSql dialecte) {
        return "select b.identifiant, b.usager_id, b.modifie_a as modifie_a, "
                + "u.prenom, u.nom, (select g.libelle from gabarit_de_note g where g.etablissement = b.etablissement "
                + "and g.code = b.gabarit order by g.version desc " + dialecte.limiter("1") + ") as libelle "
                + "from note_brouillon b join usager u on u.identifiant = b.usager_id "
                + "and u.etablissement = b.etablissement "
                + "where b.etablissement = :etablissement and b.auteur = :auteur and b.statut = 'EN_COURS' "
                + DANS_LA_PORTEE + "order by b.modifie_a desc, b.identifiant " + dialecte.limiter(":limite");
    }

    private static String formulaires(DialecteSql dialecte) {
        // « nulls last » n'existe pas sur SQL Server : la version propre à l'établissement passe devant la commune.
        return "select b.identifiant, b.usager_id, b.modifiee_a as modifie_a, "
                + "u.prenom, u.nom, coalesce((select v.titre from questionnaire_version v "
                + "where v.code = b.code_formulaire and v.numero_version = b.numero_version "
                + "and (v.etablissement = b.etablissement or v.etablissement is null) "
                + "order by case when v.etablissement is null then 1 else 0 end, v.etablissement "
                + dialecte.limiter("1") + "), b.code_formulaire) as libelle "
                + "from formulaire_saisie b join usager u on u.identifiant = b.usager_id "
                + "and u.etablissement = b.etablissement "
                + "where b.etablissement = :etablissement and b.auteur = :auteur and b.statut = 'EN_COURS' "
                + DANS_LA_PORTEE + "order by b.modifiee_a desc, b.identifiant " + dialecte.limiter(":limite");
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonATerminer> notesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee, int limite) {
        return jdbc.query(notes, parametres(contexte, portee, limite),
                (ligne, rang) -> lire(ligne, BrouillonATerminer.Nature.NOTE));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonATerminer> formulairesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                       int limite) {
        return jdbc.query(formulaires, parametres(contexte, portee, limite),
                (ligne, rang) -> lire(ligne, BrouillonATerminer.Nature.FORMULAIRE));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                    int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("auteur", contexte.identifiantUtilisateur())
                .addValue("tous", !visible.limitee())
                .addValue("oui", true)
                .addValue("equipes", visible.equipes())
                .addValue("limite", limite);
    }

    private BrouillonATerminer lire(ResultSet ligne, BrouillonATerminer.Nature nature) throws SQLException {
        return new BrouillonATerminer(dialecte.lireUuid(ligne, "identifiant"), nature,
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                ligne.getString("prenom") + " " + ligne.getString("nom"), ligne.getString("libelle"),
                InstantsEnBase.lire(ligne, "modifie_a"));
    }
}
