package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.journal.DepotJournal;
import ca.vinaitsolution.telesoin.domain.journal.EntreeJournal;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.ServiceDeclareParLePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.ServicesRendusDesServicesDeclares;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceDeclareReconnu;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Un service déclaré par un partenaire et reconnu par l'équipe devient le service rendu de l'occurrence planifiée
 * qu'il concerne (critère 8.5, ADR-0135) : réalisé, du début prévu pendant la durée déclarée, saisi a posteriori par la
 * personne qui l'a reconnu, la déclaration citée en provenance. Le rattachement est journalisé, avec l'usager.
 *
 * <p>Rien n'est créé — le service reste une déclaration — si aucune occurrence ne le porte (voir
 * {@link ServiceDeclareReconnu}) ou si le référentiel des statuts n'offre aucun statut actif de nature « réalisé ».
 * Une occurrence qui a déjà son service rendu n'en reçoit pas un second.
 */
public final class RattacherLesServicesDeclares implements ServicesRendusDesServicesDeclares {

    private final AccesAuxServicesRendus acces;
    private final DepotJournal journal;

    public RattacherLesServicesDeclares(SourcesDesServicesRendus sources, DepotJournal journal) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.journal = journal;
    }

    @Override
    public Optional<Rattachement> rattacher(ContexteAutorisation contexte, Mandat mandat,
                                            ServiceDeclareParLePartenaire reconnu) {
        ServiceDeclareReconnu declare = new ServiceDeclareReconnu(reconnu.identifiant(), reconnu.usager(),
                new MandatsDesPartenaires.MandatConfie(mandat.demande(), mandat.equipe(), mandat.confieLe(),
                        mandat.fin().map(Mandat.Fin::le)),
                reconnu.prestation().rendu(), Duration.ofMinutes(reconnu.prestation().dureeEnMinutes()),
                contexte.identifiantUtilisateur(), acces.maintenant(contexte));
        List<OccurrencePrevue> prevues = acces.sources().ailleurs().occurrences().deLEquipe(contexte, mandat.equipe(),
                journee(declare.jour(), acces.fuseau(contexte)));
        Optional<OccurrencePrevue> concernee = declare.occurrenceConcernee(prevues, acces.sources().services()
                .desOccurrences(contexte, prevues.stream().map(OccurrencePrevue::identifiant).toList()).keySet(),
                acces.maintenant(contexte));
        Optional<Statut> realise = statutRealise(contexte);
        if (concernee.isEmpty() || realise.isEmpty()) {
            return Optional.empty();
        }
        OccurrencePrevue prevue = concernee.get();
        ServiceRendu service = declare.serviceRendu(acces.nouvelIdentifiant(), acces.nouvelIdentifiant(), prevue,
                realise.get());
        acces.sources().services().confirmer(service);
        ConfirmerLesServicesRendus.constaterLaPremiereIntervention(acces, contexte, prevue,
                service.enVigueur().constat());
        journal.consigner(new EntreeJournal(acces.nouvelIdentifiant(), contexte.etablissement(),
                contexte.identifiantUtilisateur(), contexte.roles(), ActeJournalise.RATTACHER_UN_SERVICE_DECLARE,
                reconnu.usager(), acces.maintenant(contexte), 0, true, null,
                "Déclaration %s : service rendu %s, occurrence %s".formatted(reconnu.identifiant(),
                        service.identifiant(), prevue.identifiant())));
        return Optional.of(new Rattachement(prevue.identifiant(), service.identifiant()));
    }

    private static Intervalle journee(LocalDate jour, ZoneId fuseau) {
        return new Intervalle(jour.atStartOfDay(fuseau).toInstant(), jour.plusDays(1).atStartOfDay(fuseau).toInstant());
    }

    /** Le premier statut actif de nature « réalisé » au référentiel de l'établissement. */
    private Optional<Statut> statutRealise(ContexteAutorisation contexte) {
        return acces.sources().referentiels().referentiel(contexte.etablissement(), ReferentielsDesServicesRendus.STATUT)
                .proposees(Optional.empty()).stream()
                .filter(valeur -> valeur.attribut(ReferentielsDesServicesRendus.ATTRIBUT_NATURE)
                        .filter(NatureDeRealisation.REALISE.name()::equals).isPresent())
                .map(ValeurDeReferentiel::id).findFirst()
                .map(valeur -> new Statut(valeur, NatureDeRealisation.REALISE));
    }
}
