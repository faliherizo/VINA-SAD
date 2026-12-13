package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des fils d'échanges, consommé par {@link DepotEchangesJpa} seul. */
public interface FilsDEchangeRepository extends JpaRepository<FilDEchangeJpa, UUID> {

    /** Un fil et l'instant de son archivage, s'il est archivé. */
    record FilLu(FilDEchangeJpa fil, Instant archiveLe) {
    }

    boolean existsByEtablissementAndEquipe(String etablissement, UUID equipe);

    /**
     * Crée le fil, sauf si son identifiant est pris ou si l'équipe a déjà le sien : le premier fait foi, même entre deux
     * créations simultanées. Un fil connu est lu, pas réinséré (aucune ligne {@code ERROR} au journal de SQL Server);
     * seules deux créations simultanées passent la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si le fil est créé, 0 s'il existait déjà
     */
    default int creer(Fil fil) {
        UUID equipe = fil.equipe().map(choisie -> choisie.valeur()).orElse(null);
        boolean connu = existsById(fil.identifiant())
                || equipe != null && existsByEtablissementAndEquipe(fil.etablissement().code(), equipe);
        return connu ? 0 : inserer(fil, equipe);
    }

    /**
     * Insère le fil, sauf si une création simultanée vient de prendre son identifiant ou son équipe
     * ({@code on conflict do nothing} sur PostgreSQL, pour l'une et l'autre unicité; refus compté zéro sur SQL Server).
     *
     * @return 1 si le fil est inséré, 0 sinon
     */
    @Modifying
    @Query("""
            insert into FilDEchangeJpa (identifiant, etablissement, nature, nom, equipe, creePar, creeLe)
            values (:#{#fil.identifiant()}, :#{#fil.etablissement().code()}, :#{#fil.nature().name()},
                    :#{#fil.nom().orElse(null)}, :equipe, :#{#fil.creePar()}, :#{#fil.creeLe()})
            on conflict do nothing
            """)
    int inserer(@Param("fil") Fil fil, @Param("equipe") UUID equipe);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FilsDEchangeRepository$FilLu(f, a.archiveLe)
              from FilDEchangeJpa f left join ArchivageDeFilDEchangeJpa a on a.fil = f.identifiant
             where f.etablissement = :etablissement and f.identifiant = :identifiant
            """)
    List<FilLu> fil(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FilsDEchangeRepository$FilLu(f, a.archiveLe)
              from FilDEchangeJpa f left join ArchivageDeFilDEchangeJpa a on a.fil = f.identifiant
             where f.etablissement = :etablissement and f.equipe = :equipe
            """)
    List<FilLu> filDEquipe(@Param("etablissement") String etablissement, @Param("equipe") UUID equipe);

    /** Les fils hors groupe d'équipe où le compte a eu une participation, du plus ancien au plus récent. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FilsDEchangeRepository$FilLu(f, a.archiveLe)
              from FilDEchangeJpa f left join ArchivageDeFilDEchangeJpa a on a.fil = f.identifiant
             where f.etablissement = :etablissement and f.nature <> 'EQUIPE'
               and exists (select 1 from ParticipationAUnFilJpa p where p.fil = f.identifiant and p.compte = :compte)
             order by f.creeLe, f.identifiant
            """)
    List<FilLu> filsDe(@Param("etablissement") String etablissement, @Param("compte") String compte);
}
