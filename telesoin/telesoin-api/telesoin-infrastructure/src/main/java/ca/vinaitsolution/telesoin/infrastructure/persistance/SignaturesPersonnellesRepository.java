package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des signatures personnelles, consommé par {@link DepotSignaturesPersonnellesJpa}. */
public interface SignaturesPersonnellesRepository extends JpaRepository<SignaturePersonnelleJpa, String> {

    Optional<SignaturePersonnelleJpa> findByEnveloppeAndEtablissement(String enveloppe, String etablissement);

    /** La plus récente demandée par cet intervenant pour ce document. */
    Optional<SignaturePersonnelleJpa>
            findFirstByEtablissementAndTypeDocumentAndDocumentAndIntervenantOrderByOuverteLeDescEnveloppeAsc(
                    String etablissement, String typeDocument, String document, String intervenant);
}
