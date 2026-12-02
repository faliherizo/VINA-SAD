package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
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

    private static final String DANS_LA_PORTEE = "and (:tous = true or exists (select 1 from episode_suivi e "
            + "where e.usager_id = b.usager_id and e.etablissement = b.etablissement "
            + "and e.etat in ('ACTIF', 'SUSPENDU') and e.equipe_id in (:equipes))) ";

    private static final String NOTES = "select b.identifiant, b.usager_id, b.modifie_a as modifie_a, "
            + "u.prenom, u.nom, (select g.libelle from gabarit_de_note g where g.etablissement = b.etablissement "
            + "and g.code = b.gabarit order by g.version desc limit 1) as libelle "
            + "from note_brouillon b join usager u on u.identifiant = b.usager_id and u.etablissement = b.etablissement "
            + "where b.etablissement = :etablissement and b.auteur = :auteur and b.statut = 'EN_COURS' "
            + DANS_LA_PORTEE + "order by b.modifie_a desc, b.identifiant limit :limite";

    private static final String FORMULAIRES = "select b.identifiant, b.usager_id, b.modifiee_a as modifie_a, "
            + "u.prenom, u.nom, coalesce((select v.titre from questionnaire_version v where v.code = b.code_formulaire "
            + "and v.numero_version = b.numero_version and (v.etablissement = b.etablissement or v.etablissement is null) "
            + "order by v.etablissement nulls last limit 1), b.code_formulaire) as libelle "
            + "from formulaire_saisie b join usager u on u.identifiant = b.usager_id "
            + "and u.etablissement = b.etablissement "
            + "where b.etablissement = :etablissement and b.auteur = :auteur and b.statut = 'EN_COURS' "
            + DANS_LA_PORTEE + "order by b.modifiee_a desc, b.identifiant limit :limite";

    private final NamedParameterJdbcTemplate jdbc;

    public BrouillonsATerminerJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonATerminer> notesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee, int limite) {
        return jdbc.query(NOTES, parametres(contexte, portee, limite),
                (ligne, rang) -> lire(ligne, BrouillonATerminer.Nature.NOTE));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonATerminer> formulairesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                       int limite) {
        return jdbc.query(FORMULAIRES, parametres(contexte, portee, limite),
                (ligne, rang) -> lire(ligne, BrouillonATerminer.Nature.FORMULAIRE));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                    int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                .addValue("auteur", contexte.identifiantUtilisateur())
                .addValue("tous", !visible.limitee())
                .addValue("equipes", visible.equipes())
                .addValue("limite", limite);
    }

    private static BrouillonATerminer lire(ResultSet ligne, BrouillonATerminer.Nature nature) throws SQLException {
        return new BrouillonATerminer(ligne.getObject("identifiant", UUID.class), nature,
                new IdentifiantUsager(ligne.getObject("usager_id", UUID.class)),
                ligne.getString("prenom") + " " + ligne.getString("nom"), ligne.getString("libelle"),
                InstantsEnBase.lire(ligne, "modifie_a"));
    }
}
