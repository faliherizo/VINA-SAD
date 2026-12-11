package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeConservation;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.conservation.FaitsDeLUsager;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lit les dates dont courent les durées de conservation (ADR-0036) : inscription, dernière activité,
 * fin du dernier épisode. Rien d'autre du dossier n'est lu, et rien n'est rendu qu'un identifiant
 * technique et des dates.
 *
 * <p>La dernière activité est le plus récent de : l'inscription, la dernière modification de la
 * fiche, la dernière entrée du journal d'utilisation qui désigne l'usager — consultations comprises,
 * puisqu'un dossier qu'on consulte sert encore. Les gestes de la conservation elle-même (poser ou
 * lever un gel, relire le paquet d'un dossier archivé, ADR-0092) n'en sont pas : geler un dossier ou en
 * relire l'archive ne doit pas en repousser l'échéance.
 */
@Component
public class FaitsDeConservationJdbc implements FaitsDeConservation {

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public FaitsDeConservationJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<FaitsDeLUsager> usagers(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select u.identifiant, u.creee_a, greatest(u.creee_a, coalesce(u.modifiee_a, u.creee_a), "
                        + "coalesce((select max(j.survenu_a) from journal_utilisation j where j.etablissement = "
                        + "u.etablissement and j.usager_id = u.identifiant and j.acte not in (?, ?, ?)), u.creee_a)) as derniere_activite, (select max(e.cloture_a) from episode_suivi e "
                        + "where e.etablissement = u.etablissement and e.usager_id = u.identifiant) as fin_des_episodes, "
                        + "(select count(*) from episode_suivi e where e.etablissement = u.etablissement and "
                        + "e.usager_id = u.identifiant and e.cloture_a is null) as episodes_ouverts "
                        + "from usager u where u.etablissement = ? order by u.identifiant")
                .params(ActeJournalise.POSER_UN_GEL.name(), ActeJournalise.LEVER_UN_GEL.name(),
                        ActeJournalise.TELECHARGER_UNE_ARCHIVE.name(), etablissement.code())
                .query((ligne, rang) -> {
                    Instant fin = Horodatages.depuisBase(ligne, "fin_des_episodes");
                    return new FaitsDeLUsager(dialecte.lireUuid(ligne, "identifiant"),
                            Horodatages.depuisBase(ligne, "creee_a"), Horodatages.depuisBase(ligne, "derniere_activite"),
                            ligne.getLong("episodes_ouverts") > 0 ? Optional.empty() : Optional.ofNullable(fin));
                }).list();
    }

    @Override
    @Transactional(readOnly = true)
    public boolean usagerPresent(IdentifiantEtablissement etablissement, UUID usager) {
        return jdbc.sql("select count(*) from usager where etablissement = ? and identifiant = ?")
                .params(etablissement.code(), usager).query(Long.class).single() > 0;
    }

    /**
     * ADR-0091 : de chaque pièce jointe, l'identifiant, l'usager, la catégorie (et son code) et le dépôt; ni titre ni
     * nom de fichier. Les pièces retirées en sont : retirées du dossier courant, elles y restent conservées.
     */
    @Override
    @Transactional(readOnly = true)
    public List<FaitsDUnePiece> piecesJointes(IdentifiantEtablissement etablissement) {
        return jdbc.sql("select p.identifiant, p.usager_id, p.categorie_valeur_id, v.code, p.deposee_le "
                        + "from piece_jointe p join valeur_referentiel v on v.id = p.categorie_valeur_id "
                        + "where p.etablissement = ? order by p.usager_id, p.deposee_le, p.identifiant")
                .params(etablissement.code())
                .query((ligne, rang) -> new FaitsDUnePiece(dialecte.lireUuid(ligne, "identifiant"),
                        dialecte.lireUuid(ligne, "usager_id"),
                        new IdentifiantValeur(dialecte.lireUuid(ligne, "categorie_valeur_id")), ligne.getString("code"),
                        Horodatages.depuisBase(ligne, "deposee_le"))).list();
    }

    @Override
    @Transactional(readOnly = true)
    public long entreesDuJournalAvant(IdentifiantEtablissement etablissement, Instant avant, Set<UUID> geles) {
        return jdbc.sql("select count(*) from journal_utilisation where etablissement = :etablissement "
                        + "and survenu_a < :avant and (rang is null or rang < :premierGele) "
                        + "and (usager_id is null or usager_id not in (:geles))")
                .param("etablissement", etablissement.code()).param("avant", Horodatages.versBase(avant))
                .param("premierGele", RetenueDuJournal.premierRang(jdbc, dialecte, etablissement, geles))
                .param("geles", RetenueDuJournal.liste(geles, dialecte)).query(Long.class).single();
    }
}
