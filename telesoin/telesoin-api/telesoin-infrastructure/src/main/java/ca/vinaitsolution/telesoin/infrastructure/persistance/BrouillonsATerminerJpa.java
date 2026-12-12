package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LectureDesBrouillonsATerminer;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JPA de la lecture « mes brouillons » (US-573, Q-E01-1; ADR-0181, note 6; ADR-0229) : brouillons de notes
 * (Liquibase 100) et saisies de formulaires (Liquibase 079) en cours de l'auteur, dans l'établissement du contexte et
 * la portée d'équipe de la personne, les plus récents d'abord.
 */
@Repository
public class BrouillonsATerminerJpa implements LectureDesBrouillonsATerminer {

    private final BrouillonsATerminerRepository brouillons;

    public BrouillonsATerminerJpa(BrouillonsATerminerRepository brouillons) {
        this.brouillons = brouillons;
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonATerminer> notesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee, int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return enDomaine(brouillons.notes(contexte.etablissement().code(), contexte.identifiantUtilisateur(),
                !visible.limitee(), visible.equipes(), Limit.of(limite)), BrouillonATerminer.Nature.NOTE);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BrouillonATerminer> formulairesEnCours(ContexteAutorisation contexte, PorteeDeLecture portee,
                                                       int limite) {
        PorteeEnRequete visible = PorteeEnRequete.de(portee);
        return enDomaine(brouillons.formulaires(contexte.etablissement().code(), contexte.identifiantUtilisateur(),
                !visible.limitee(), visible.equipes(), Limit.of(limite)), BrouillonATerminer.Nature.FORMULAIRE);
    }

    private static List<BrouillonATerminer> enDomaine(List<BrouillonsATerminerRepository.BrouillonLu> lus,
                                                      BrouillonATerminer.Nature nature) {
        return lus.stream().map(lu -> new BrouillonATerminer(lu.identifiant(), nature,
                new IdentifiantUsager(lu.usager()), lu.prenom() + " " + lu.nom(), lu.libelle(), lu.modifieA()))
                .toList();
    }
}
