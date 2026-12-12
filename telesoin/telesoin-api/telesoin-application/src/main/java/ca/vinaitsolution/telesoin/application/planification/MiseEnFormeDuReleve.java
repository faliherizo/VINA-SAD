package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueAdresse;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueAffectation;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueChoix;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueEquipe;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueRendezVous;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueTache;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueUsager;
import ca.vinaitsolution.telesoin.application.planification.ReleverLesHoraires.SourcesDuReleve;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.ReferentielsDeLaPlanification;
import ca.vinaitsolution.telesoin.domain.planification.RendezVousPlanifie;
import ca.vinaitsolution.telesoin.domain.planification.StatutAuReleve;
import ca.vinaitsolution.telesoin.domain.planification.TacheAssociee;
import ca.vinaitsolution.telesoin.domain.planification.TrancheDeRendezVous;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * La mise en forme d'une page du relevé des horaires (critère 17.6; ADR-0231) : usagers, fiches, tâches et
 * référentiels lus une fois pour la page, puis chaque rendez-vous écrit au calendrier de l'établissement.
 */
final class MiseEnFormeDuReleve {

    private static final DateTimeFormatter HEURE = DateTimeFormatter.ofPattern("HH:mm");
    private static final Map<StatutAuReleve, String> LIBELLES = Map.of(StatutAuReleve.PREVU, "Prévu",
            StatutAuReleve.DEPLACE, "Déplacé", StatutAuReleve.SUSPENDU, "Suspendu", StatutAuReleve.ANNULE, "Annulé");

    private final Map<IdentifiantUsager, Usager> usagers;
    private final Map<IdentifiantUsager, AdresseDeLUsager> adresses;
    private final Map<IdentifiantUsager, List<TacheAssociee>> taches;
    private final Referentiel services;
    private final Referentiel modes;

    private MiseEnFormeDuReleve(Map<IdentifiantUsager, Usager> usagers,
                                Map<IdentifiantUsager, AdresseDeLUsager> adresses,
                                Map<IdentifiantUsager, List<TacheAssociee>> taches, List<Referentiel> referentiels) {
        this.usagers = usagers;
        this.adresses = adresses;
        this.taches = taches;
        this.services = referentiels.get(0);
        this.modes = referentiels.get(1);
    }

    /** Ce qu'il faut pour écrire cette page, lu en une fois. */
    static MiseEnFormeDuReleve pour(SourcesDeLaPlanification sources, SourcesDuReleve releve,
                                    ContexteAutorisation contexte, TrancheDeRendezVous tranche) {
        Set<IdentifiantUsager> designes = tranche.rendezVous().stream()
                .flatMap(rendezVous -> rendezVous.usager().stream()).collect(Collectors.toSet());
        List<Referentiel> referentiels = List.of(
                sources.referentiels().referentiel(contexte.etablissement(), ReferentielsDeLOrganisation.SERVICE_OFFERT),
                sources.referentiels().referentiel(contexte.etablissement(), ReferentielsDeLaPlanification.MODE));
        if (designes.isEmpty()) {
            return new MiseEnFormeDuReleve(Map.of(), Map.of(), Map.of(), referentiels);
        }
        return new MiseEnFormeDuReleve(
                sources.dossiers().usagers().parIdentifiants(contexte, designes).stream()
                        .collect(Collectors.toMap(Usager::identifiant, Function.identity(), (un, autre) -> un)),
                adresses(releve.fiches().deCes(contexte, designes)),
                releve.taches().ouvertesDe(contexte, designes).stream()
                        .collect(Collectors.groupingBy(TacheAssociee::usager)), referentiels);
    }

    /* Le lieu de prestation de chaque fiche, ou à défaut sa première adresse. */
    private static Map<IdentifiantUsager, AdresseDeLUsager> adresses(List<FicheUsager> fiches) {
        return fiches.stream().flatMap(fiche -> fiche.contenu().lieuDePrestation()
                        .or(() -> fiche.contenu().adresses().stream().findFirst())
                        .map(adresse -> Map.entry(fiche.usager(), adresse)).stream())
                .collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (une, autre) -> une));
    }

    List<VueRendezVous> vues(List<RendezVousPlanifie> rendezVous, ZoneId fuseau) {
        return rendezVous.stream().map(un -> vue(un, fuseau)).toList();
    }

    private VueRendezVous vue(RendezVousPlanifie rendezVous, ZoneId fuseau) {
        ZonedDateTime debut = rendezVous.debut().atZone(fuseau);
        ZonedDateTime fin = rendezVous.fin().atZone(fuseau);
        return new VueRendezVous(rendezVous.identifiant().toString(), rendezVous.intervention().toString(),
                rendezVous.jour().toString(), HEURE.format(debut), HEURE.format(fin), iso(debut), iso(fin),
                (int) Duration.between(rendezVous.debut(), rendezVous.fin()).toMinutes(), rendezVous.statut().name(),
                LIBELLES.get(rendezVous.statut()), new VueEquipe(rendezVous.equipe().identifiant().toString(),
                rendezVous.equipe().libelle()), affectations(rendezVous), rendezVous.usager().map(this::usager)
                .orElse(null), rendezVous.prestation().lieu(), choix(services, rendezVous.prestation().service()),
                choix(modes, rendezVous.prestation().mode()), rendezVous.usager().map(usager -> taches(usager, fuseau))
                .orElse(List.of()));
    }

    private static List<VueAffectation> affectations(RendezVousPlanifie rendezVous) {
        return rendezVous.affectations().stream()
                .map(affectation -> new VueAffectation(affectation.intervenant(), affectation.nom().orElse(null)))
                .toList();
    }

    private VueUsager usager(IdentifiantUsager identifiant) {
        Optional<Usager> lu = Optional.ofNullable(usagers.get(identifiant));
        return new VueUsager(identifiant.toString(), lu.map(Usager::nom).orElse(null),
                lu.map(Usager::prenom).orElse(null), Optional.ofNullable(adresses.get(identifiant))
                .map(MiseEnFormeDuReleve::adresse).orElse(null));
    }

    private static VueAdresse adresse(AdresseDeLUsager adresse) {
        return new VueAdresse(adresse.postale(), adresse.adresseCivique(), adresse.complement().orElse(null),
                adresse.municipalite(), adresse.province().orElse(null), adresse.codePostal().orElse(null),
                adresse.indications().orElse(null));
    }

    private List<VueTache> taches(IdentifiantUsager usager, ZoneId fuseau) {
        return taches.getOrDefault(usager, List.of()).stream()
                .map(tache -> new VueTache(tache.identifiant().toString(), tache.libelle(),
                        iso(tache.echeance().atZone(fuseau)), tache.etat(), tache.assigneeA().orElse(null)))
                .toList();
    }

    /* Une valeur retirée du référentiel depuis la planification garde au moins son identifiant. */
    private static VueChoix choix(Referentiel referentiel, IdentifiantValeur valeur) {
        return referentiel.valeurs().stream().filter(candidate -> candidate.id().equals(valeur)).findFirst()
                .map(trouvee -> new VueChoix(trouvee.code(), trouvee.libelles().francais()))
                .orElseGet(() -> new VueChoix(valeur.valeur().toString(), null));
    }

    private static String iso(ZonedDateTime moment) {
        return DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(moment.truncatedTo(ChronoUnit.SECONDS));
    }
}
