package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des invités aux appels de fil, consommé par {@link DepotAppelsDeFilJpa} seul. */
public interface InvitesAUnAppelDeFilRepository
        extends JpaRepository<InviteAUnAppelDeFilJpa, InviteAUnAppelDeFilJpa.Cle> {

    /**
     * Range l'invité de l'appel : inscrit s'il est neuf, sinon son état et ses instants remplacent les précédents, sans
     * tentative d'insertion pour un invité connu; {@link #inserer} départage deux gestes simultanés.
     */
    default void ranger(UUID appel, IdentifiantEtablissement etablissement, AppelDeFil.Invite invite) {
        if (existsById(new InviteAUnAppelDeFilJpa.Cle(appel, invite.compte()))
                || inserer(appel, etablissement.code(), invite) == 0) {
            remplacer(appel, invite);
        }
    }

    /**
     * Insère l'invité, sauf si un geste simultané vient de l'inscrire ({@code on conflict do nothing} sur PostgreSQL;
     * refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si l'invité est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into InviteAUnAppelDeFilJpa (appel, compte, etablissement, etat, rejointLe, partiLe)
            values (:appel, :#{#invite.compte()}, :etablissement, :#{#invite.etat().name()},
                    :#{#invite.rejointLe().orElse(null)}, :#{#invite.partiLe().orElse(null)})
            on conflict do nothing
            """)
    int inserer(@Param("appel") UUID appel, @Param("etablissement") String etablissement,
                @Param("invite") AppelDeFil.Invite invite);

    @Modifying
    @Query("""
            update InviteAUnAppelDeFilJpa i set i.etat = :#{#invite.etat().name()},
                   i.rejointLe = :#{#invite.rejointLe().orElse(null)}, i.partiLe = :#{#invite.partiLe().orElse(null)}
             where i.appel = :appel and i.compte = :#{#invite.compte()}
            """)
    int remplacer(@Param("appel") UUID appel, @Param("invite") AppelDeFil.Invite invite);

    List<InviteAUnAppelDeFilJpa> findByEtablissementAndAppelInOrderByCompteAsc(String etablissement,
                                                                             Collection<UUID> appels);
}
