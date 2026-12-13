package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.signature.Issue;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des documents signés, en ajout seul, consommé par {@link DepotDossiersDeSignatureJpa}. */
public interface DocumentsSignesRepository extends JpaRepository<DocumentSigneJpa, UUID> {

    Optional<DocumentSigneJpa> findByEtablissementAndTypeDocumentAndDocument(String etablissement, String typeDocument,
                                                                            String document);

    /**
     * Les documents qui attendent encore : aucun refus, et moins d'actes que la signature de l'auteur et celles que son
     * circuit attend. Le domaine recalcule l'étape ouverte.
     */
    @Query("""
            select d from DocumentSigneJpa d
            where d.etablissement = :etablissement
              and not exists (select r.identifiant from ActeDeSignatureJpa r
                              where r.documentSigne = d.identifiant and r.issue = :refus)
              and (select count(a.identifiant) from ActeDeSignatureJpa a where a.documentSigne = d.identifiant)
                  < 1 + (select coalesce(sum(e.signaturesRequises), 0) from EtapeDeDocumentSigneJpa e
                         where e.porteur = d.identifiant)
            """)
    List<DocumentSigneJpa> enAttente(@Param("etablissement") String etablissement, @Param("refus") Issue refus);
}
