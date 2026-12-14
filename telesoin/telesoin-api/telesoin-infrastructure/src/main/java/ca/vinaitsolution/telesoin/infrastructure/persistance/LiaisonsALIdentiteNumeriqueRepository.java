package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des liaisons à l'identité numérique, consommé par {@link DepotLiaisonsALIdentiteNumeriqueJpa} seul. */
public interface LiaisonsALIdentiteNumeriqueRepository
        extends JpaRepository<LiaisonALIdentiteNumeriqueJpa, LiaisonALIdentiteNumeriqueJpa.Cle> {

    Optional<LiaisonALIdentiteNumeriqueJpa> findByEtablissementAndEmetteurAndSujet(String etablissement,
                                                                                    String emetteur, String sujet);

    Optional<LiaisonALIdentiteNumeriqueJpa> findByEtablissementAndEmetteurAndCompte(String etablissement,
                                                                                     String emetteur, String compte);
}
