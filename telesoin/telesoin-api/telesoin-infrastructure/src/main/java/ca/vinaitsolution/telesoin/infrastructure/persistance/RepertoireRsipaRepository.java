package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

/**
 * Lecture des usagers qu'un fichier du RSIPA désigne, consommée par {@link RepertoireRsipaDesUsagersJpa} seul : des
 * projections du registre des usagers et des identifiants sources de leurs fiches, sans rien charger d'autre.
 */
public interface RepertoireRsipaRepository extends Repository<UsagerJpa, UUID> {

    /** Un usager trouvé, sous la valeur qui l'a désigné (son NAM, ou l'identifiant source de sa fiche). */
    record UsagerTrouve(String valeur, UUID identifiant, String nom, String prenom, LocalDate naissance) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RepertoireRsipaRepository$UsagerTrouve(
                       u.nam, u.identifiant, u.nom, u.prenom, u.dateDeNaissance)
              from UsagerJpa u
             where u.etablissement = :etablissement and u.nam in :nams
            """)
    List<UsagerTrouve> parNams(@Param("etablissement") String etablissement, @Param("nams") Collection<String> nams);

    /**
     * Les usagers dont la fiche porte l'un de ces identifiants sources, dans un système dont le code ou le code externe
     * est celui-ci (en majuscules).
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.RepertoireRsipaRepository$UsagerTrouve(
                       i.valeur, u.identifiant, u.nom, u.prenom, u.dateDeNaissance)
              from IdentifiantSourceDeLaFicheJpa i
              join ValeurReferentielJpa v on v.id = i.systeme
              join UsagerJpa u on u.identifiant = i.usagerId and u.etablissement = i.etablissement
             where i.etablissement = :etablissement and v.typeCle = 'systeme-source'
               and (upper(v.code) = :systeme or upper(v.codeExterne) = :systeme) and i.valeur in :valeurs
             order by i.valeur, u.nom, u.prenom, u.identifiant
            """)
    List<UsagerTrouve> parIdentifiantsSources(@Param("etablissement") String etablissement,
                                              @Param("systeme") String systeme,
                                              @Param("valeurs") Collection<String> valeurs);
}
