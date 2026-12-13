package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Appareils mobiles enregistrés pour les notifications poussées (ADR-0095, Liquibase 136; ADR-0229). */
@Repository
public class DepotJetonsDAppareilJpa implements DepotJetonsDAppareil {

    private final JetonsDAppareilRepository jetons;

    public DepotJetonsDAppareilJpa(JetonsDAppareilRepository jetons) {
        this.jetons = jetons;
    }

    @Override
    @Transactional
    public void enregistrer(JetonDAppareil jeton) {
        jetons.enregistrer(jeton);
    }

    @Override
    @Transactional(readOnly = true)
    public List<JetonDAppareil> deLUtilisateur(IdentifiantEtablissement etablissement, String utilisateur) {
        return jetons.findByEtablissementAndUtilisateurOrderByEnregistreLeAscJetonAsc(etablissement.code(), utilisateur)
                .stream().map(JetonDAppareilJpa::versDomaine).toList();
    }

    /** Un jeton inconnu n'a rien à retirer : le retrait est sans effet. */
    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, String jeton) {
        jetons.deleteById(new JetonDAppareilJpa.Cle(etablissement.code(), jeton));
    }
}
