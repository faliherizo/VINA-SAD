package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.DetectionSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.EvenementSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.InscriptionSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.QualificationSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.RapportSecuriteJpa;
import ca.vinaitsolution.telesoin.infrastructure.persistance.RegistreDeSecuriteJpa.SignalementSecuriteJpa;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Lectures du registre des événements de sécurité (FONC-S08). Des {@link Repository} et non des
 * {@code JpaRepository} : aucune méthode {@code save} ni {@code delete} n'est offerte — l'écriture passe
 * par {@code persist}, qui insère ou échoue, jamais ne met à jour.
 */
public final class RepositoriesDeSecurite {

    private RepositoriesDeSecurite() {
    }

    public interface EvenementsSecurite extends Repository<EvenementSecuriteJpa, UUID> {

        List<EvenementSecuriteJpa> findByEtablissementOrderByOuvertADesc(String etablissement);

        List<EvenementSecuriteJpa> findAllByOrderByOuvertADesc();

        Optional<EvenementSecuriteJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);
    }

    public interface SignalementsSecurite extends Repository<SignalementSecuriteJpa, UUID> {

        List<SignalementSecuriteJpa> findByEvenementIn(Collection<UUID> evenements);
    }

    public interface InscriptionsSecurite extends Repository<InscriptionSecuriteJpa, UUID> {

        List<InscriptionSecuriteJpa> findByEvenementInOrderByInscriteA(Collection<UUID> evenements);
    }

    public interface RapportsSecurite extends Repository<RapportSecuriteJpa, UUID> {

        List<RapportSecuriteJpa> findByEvenementIn(Collection<UUID> evenements);
    }

    public interface DetectionsSecurite extends Repository<DetectionSecuriteJpa, UUID> {

        @Query("""
                select d from DetectionSecuriteJpa d
                where not exists (select q from QualificationSecuriteJpa q where q.detection = d.identifiant)
                order by d.releveA
                """)
        List<DetectionSecuriteJpa> aQualifier();

        List<DetectionSecuriteJpa> findByEtablissementAndReleveAAfter(String etablissement, Instant depuis);

        Optional<DetectionSecuriteJpa> findByIdentifiantAndEtablissement(UUID identifiant, String etablissement);
    }

    public interface QualificationsSecurite extends Repository<QualificationSecuriteJpa, UUID> {

        List<QualificationSecuriteJpa> findByDetectionIn(Collection<UUID> detections);
    }

    /**
     * Les traces que relit la détection, prises là où la plateforme les écrit déjà. Rattaché au journal
     * par commodité de Spring Data; les requêtes visent aussi les comptes et les trames.
     */
    public interface SignauxDeSecurite extends Repository<EntreeJournalJpa, UUID> {

        // Les copies versées par l'exploitation (provenance renseignée) ne sont pas des refus de l'établissement.
        @Query("""
                select j.auteur, j.survenuA from EntreeJournalJpa j
                where j.etablissement = :etablissement and j.reussi = false and j.provenance is null
                  and j.survenuA > :depuis and j.survenuA <= :jusqua
                """)
        List<Object[]> refus(@Param("etablissement") String etablissement, @Param("depuis") Instant depuis,
                             @Param("jusqua") Instant jusqua);

        @Query("""
                select c.identifiant, c.verrouilleJusqua from CompteJpa c
                where c.etablissement = :etablissement and c.verrouilleJusqua > :depuis and c.verrouilleJusqua <= :jusqua
                """)
        List<Object[]> finsDeVerrou(@Param("etablissement") String etablissement, @Param("depuis") Instant depuis,
                                    @Param("jusqua") Instant jusqua);

        /*
         * « INCONNU » et « APPAREIL_NON_APPAIRE » sont ce qu'archive RecevoirUneTrame pour un appareil sans
         * appairage actif. La trame est rattachée à l'établissement du dernier appairage de l'appareil : un
         * appareil qui n'a jamais été apparié n'appartient à aucun établissement, et n'est pas relevé ici.
         */
        @Query("""
                select t.numeroDeSerie, t.recueA from TrameRecueJpa t
                where t.etablissement = 'INCONNU' and t.resultat = 'APPAREIL_NON_APPAIRE'
                  and t.recueA > :depuis and t.recueA <= :jusqua
                  and exists (select a from AppairageAppareilJpa a
                              where a.numeroDeSerie = t.numeroDeSerie and a.etablissement = :etablissement
                                and a.appaireA = (select max(b.appaireA) from AppairageAppareilJpa b
                                                  where b.numeroDeSerie = t.numeroDeSerie))
                """)
        List<Object[]> tramesInconnues(@Param("etablissement") String etablissement, @Param("depuis") Instant depuis,
                                       @Param("jusqua") Instant jusqua);
    }
}
