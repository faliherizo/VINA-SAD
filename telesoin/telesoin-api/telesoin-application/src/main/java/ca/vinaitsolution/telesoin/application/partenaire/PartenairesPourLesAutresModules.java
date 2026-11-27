package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires.PartenaireDestinataire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce que le répertoire des partenaires répond aux autres modules, par les ports qu'ils déclarent (ADR-0047) :
 * l'orientation d'une demande vers un partenaire (module des demandes) et la confirmation d'un service par le
 * partenaire (module des services rendus). Pas un cas d'utilisation : ni permission ni journal ici, c'est
 * l'appelant qui les exige et les inscrit.
 */
public class PartenairesPourLesAutresModules {

    private final AccesAuxPartenaires acces;

    public PartenairesPourLesAutresModules(SourcesDesPartenaires sources) {
        this.acces = new AccesAuxPartenaires(sources);
    }

    /** Le partenaire tel que l'orientation d'une demande doit le connaître, s'il est au répertoire. */
    public Optional<PartenaireDestinataire> destinataire(ContexteAutorisation contexte, UUID partenaire) {
        return acces.sources().partenaires().partenaire(contexte, partenaire)
                .filter(trouve -> trouve.etablissement().equals(contexte.etablissement()))
                .map(trouve -> new PartenaireDestinataire(trouve.identifiant(), trouve.fiche().nom(),
                        trouve.estActif() && acces.reglesDe(contexte, trouve.fiche().type())
                                .ouvre(FonctionDuPortail.ORIENTATIONS),
                        RedactionDesPartenaires.servicesCouverts(acces.sources().partenaires()
                                .ententes(contexte, trouve.identifiant()), acces.aujourdhui(contexte))));
    }

    /**
     * Les mandats sur lesquels la personne peut confirmer un service (critère 8.5) : ceux du partenaire auquel
     * son compte est rattaché, si les règles de son type ouvrent la confirmation des services et que la personne en
     * remplit les conditions d'accès (ADR-0141), dans la durée maximale du type, et dont l'usager admet le partage
     * avec les partenaires. Terminés compris : un service rendu avant la fin se confirme après.
     */
    public List<Mandat> mandatsDeLaPersonne(ContexteAutorisation contexte) {
        Optional<AuPortail> auPortail = acces.auPortail(contexte)
                .filter(trouve -> acces.peutUtiliser(contexte, trouve, FonctionDuPortail.CONFIRMATION_DES_SERVICES));
        return auPortail.map(trouve -> acces.sources().mandats().duPartenaire(contexte, trouve.partenaire()
                        .identifiant()).stream()
                .filter(mandat -> trouve.regles().mandatDansLaDuree(mandat.confieLe(), acces.maintenant(contexte)))
                .filter(mandat -> acces.admetLePartage(contexte, mandat.usager())).toList()).orElse(List.of());
    }
}
