package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.domain.demande.PartenairesDestinataires.PartenaireDestinataire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ReferentielsDesPartenaires;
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
                        trouve.estActif() && acces.typePermet(contexte, trouve.fiche().type(),
                                ReferentielsDesPartenaires.ACCES_AU_PORTAIL),
                        RedactionDesPartenaires.servicesCouverts(acces.sources().partenaires()
                                .ententes(contexte, trouve.identifiant()), acces.aujourdhui(contexte))));
    }

    /**
     * Les mandats sur lesquels la personne peut confirmer un service (critère 8.5) : ceux du partenaire auquel
     * son compte est rattaché, s'il ouvre le portail et que son type confirme les services, et dont l'usager
     * admet le partage avec les partenaires. Terminés compris : un service rendu avant la fin se confirme après.
     */
    public List<Mandat> mandatsDeLaPersonne(ContexteAutorisation contexte) {
        Optional<Partenaire> partenaire = acces.partenaireDeLaPersonne(contexte)
                .filter(trouve -> acces.typePermet(contexte, trouve.fiche().type(),
                        ReferentielsDesPartenaires.CONFIRME_LES_SERVICES));
        return partenaire.map(trouve -> acces.sources().mandats().duPartenaire(contexte, trouve.identifiant()).stream()
                .filter(mandat -> acces.admetLePartage(contexte, mandat.usager())).toList()).orElse(List.of());
    }
}
