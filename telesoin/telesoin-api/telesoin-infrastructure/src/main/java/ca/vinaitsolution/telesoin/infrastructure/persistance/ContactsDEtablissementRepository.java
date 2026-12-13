package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des contacts de l'organisme, consommé par {@link DepotContactsJpa} seul. */
public interface ContactsDEtablissementRepository
        extends JpaRepository<ContactDEtablissementJpa, ContactDEtablissementJpa.Cle> {

    List<ContactDEtablissementJpa> findByEtablissementOrderByRangAsc(String etablissement);
}
