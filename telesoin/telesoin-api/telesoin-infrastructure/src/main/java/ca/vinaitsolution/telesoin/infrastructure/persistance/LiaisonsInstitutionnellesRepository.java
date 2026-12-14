package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des liaisons institutionnelles, consommé par {@link DepotLiaisonsInstitutionnellesJpa} seul. */
public interface LiaisonsInstitutionnellesRepository
        extends JpaRepository<LiaisonInstitutionnelleJpa, LiaisonInstitutionnelleJpa.Cle> {

    Optional<LiaisonInstitutionnelleJpa> findByEtablissementAndEmetteurAndSujetAndRetireeLeIsNull(
            String etablissement, String emetteur, String sujet);

    Optional<LiaisonInstitutionnelleJpa> findByEtablissementAndEmetteurAndCompteAndRetireeLeIsNull(
            String etablissement, String emetteur, String compte);

    Optional<LiaisonInstitutionnelleJpa> findFirstByEtablissementAndEmetteurAndObjetAndRetireeLeIsNullOrderByLieeAAsc(
            String etablissement, String emetteur, String objet);
}
