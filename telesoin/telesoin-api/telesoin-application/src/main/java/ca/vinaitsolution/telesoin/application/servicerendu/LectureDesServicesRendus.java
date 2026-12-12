package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueChoix;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueDecision;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueEcart;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueMotif;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueServiceRendu;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueStatut;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueVersion;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueAppel;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VuePosition;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VuePreuve;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueSignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PositionALaConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.TraceManuscrite;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDEcart;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReferentielsDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * La mise en forme des services rendus pour une requête (ADR-0043) : référentiels, usagers et équipes lus
 * une fois, heures rendues au fuseau de l'établissement.
 */
final class LectureDesServicesRendus {

    private static final Map<NatureDEcart, String> ECARTS = new EnumMap<>(Map.of(
            NatureDEcart.SANS_AUTORISATION, "Sans autorisation : aucune demande ni aucun plan en vigueur ne l'autorise",
            NatureDEcart.HORS_AUTORISATION, "Service hors de ce qu'autorise la demande",
            NatureDEcart.NON_CONFIRME, "Occurrence passée dont le service n'est pas confirmé",
            NatureDEcart.NON_ENTIEREMENT_REALISE, "Service qui n'a pas été entièrement réalisé",
            NatureDEcart.SERVICE_DIFFERENT_DU_PLANIFIE, "Service rendu différent du service planifié",
            NatureDEcart.DUREE_DIFFERENTE_DU_PLANIFIE, "Durée rendue différente de la durée planifiée",
            NatureDEcart.FACTURE_EN_ECART, "Facturé par un prestataire, en écart avec l'autorisé ou le réalisé"));

    private final AccesAuxServicesRendus acces;
    private final ContexteAutorisation contexte;
    private final ZoneId fuseau;
    private final Map<String, Referentiel> referentiels = new HashMap<>();
    private final Map<IdentifiantUsager, String> usagers;
    private final Map<IdentifiantEquipe, String> equipes;

    private LectureDesServicesRendus(AccesAuxServicesRendus acces, ContexteAutorisation contexte,
                                     Map<IdentifiantUsager, String> usagers, Map<IdentifiantEquipe, String> equipes) {
        this.acces = acces;
        this.contexte = contexte;
        this.fuseau = acces.fuseau(contexte);
        this.usagers = usagers;
        this.equipes = equipes;
    }

    static LectureDesServicesRendus pour(AccesAuxServicesRendus acces, ContexteAutorisation contexte,
                                         Collection<OccurrencePrevue> prevues) {
        Set<IdentifiantUsager> designes = prevues.stream().flatMap(prevue -> prevue.usager().stream())
                .collect(Collectors.toSet());
        Map<IdentifiantUsager, String> usagers = designes.isEmpty() ? Map.of()
                : acces.sources().ailleurs().usagers().parIdentifiants(contexte, designes).stream()
                        .collect(Collectors.toMap(Usager::identifiant, Usager::nomAffichage));
        Map<IdentifiantEquipe, String> equipes = acces.sources().ailleurs().organisation().equipes(contexte, null)
                .stream().collect(Collectors.toMap(Equipe::identifiant, Equipe::libelle, (une, autre) -> une));
        return new LectureDesServicesRendus(acces, contexte, usagers, equipes);
    }

    String usager(IdentifiantUsager usager) {
        return usagers.getOrDefault(usager, "Usager");
    }

    String usager(OccurrencePrevue prevue) {
        return prevue.usager().map(usager -> usagers.getOrDefault(usager, "Usager")).orElse(null);
    }

    String equipe(OccurrencePrevue prevue) {
        return equipes.getOrDefault(prevue.equipe(), "Équipe");
    }

    LocalDateTime local(Instant instant) {
        return LocalDateTime.ofInstant(instant, fuseau);
    }

    VueValeur service(IdentifiantValeur id) {
        return valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, id);
    }

    VueServiceRendu service(ServiceRendu service) {
        return new VueServiceRendu(service.identifiant().toString(), service.entete().occurrence().toString(),
                service.versions().stream().map(version -> version(service, version)).toList(),
                service.correctionEnAttente().map(VersionDuServiceRendu::numero).orElse(null));
    }

    VueVersion version(ServiceRendu service, VersionDuServiceRendu version) {
        ConstatDuService constat = version.constat();
        Realisation rendu = constat.realisation().orElse(null);
        VueDecision decision = service.decision(version).map(trouvee -> new VueDecision(trouvee.approuvee(),
                trouvee.par(), trouvee.le(), trouvee.motif().orElse(null))).orElse(null);
        return new VueVersion(version.numero(), service.situation(version).name(),
                valeur(ReferentielsDesServicesRendus.STATUT, constat.statut().valeur()), constat.nature().name(),
                service(constat.service()), rendu == null ? null : local(rendu.periode().debut()),
                rendu == null ? null : local(rendu.periode().fin()), rendu == null ? null : rendu.duree().toMinutes(),
                rendu == null ? null : rendu.lieu(), rendu == null ? List.of() : rendu.taches().stream()
                        .map(tache -> valeur(ReferentielsDesServicesRendus.TACHE, tache))
                        .sorted(Comparator.comparing(VueValeur::libelle)).toList(),
                constat.justification().map(motif -> valeur(ReferentielsDesServicesRendus.MOTIF, motif.motif()))
                        .orElse(null),
                constat.justification().flatMap(motif -> motif.precision()).orElse(null),
                version.signature().auteur(), version.signature().le(), version.signature().mode().name(),
                version.signature().provenance().orElse(null), version.motifDeCorrection().orElse(null), decision,
                version.signature().preuve().map(this::preuve).orElse(null),
                rendu == null ? null : rendu.mode()
                        .map(mode -> valeur(ReferentielsDesServicesRendus.MODE_DE_REALISATION, mode)).orElse(null));
    }

    /** La preuve à l'écran (ADR-0103) : la partie de son mécanisme, les autres vides. */
    VuePreuve preuve(PreuveDeConfirmation preuve) {
        return switch (preuve) {
            case SignatureDeLUsager signee -> new VuePreuve(new VueSignatureDeLUsager(signee.nom(),
                    signee.qualite().name(), signee.trace().map(TraceManuscrite::chemin).orElse(null),
                    signee.recapitulatif(), signee.sceau().empreinte(), signee.sceau().fournisseur(),
                    signee.sceau().horodate(), signee.sceau().scelleLe(), signee.estIntegre(),
                    signee.enveloppe().orElse(null)), null, null);
            case PositionALaConfirmation position -> new VuePreuve(null, new VuePosition(position.constat().name(),
                    position.distanceMetres().orElse(null), position.toleranceMetres()), null);
            case AppelDeConfirmation appel -> new VuePreuve(null, null, new VueAppel(local(appel.appeleLe()),
                    appel.joint(), appel.interlocuteur().orElse(null), appel.issue()));
        };
    }

    static List<VueEcart> ecarts(Set<NatureDEcart> natures) {
        return natures.stream().sorted().map(nature -> new VueEcart(nature.name(), ECARTS.get(nature))).toList();
    }

    String statut(ServiceRendu service) {
        return valeur(ReferentielsDesServicesRendus.STATUT, service.enVigueur().constat().statut().valeur()).libelle();
    }

    /** Les valeurs actives de chaque liste de la saisie, et les natures que l'établissement fait justifier. */
    VueChoix choix(ReglesDesServicesRendus regles) {
        return new VueChoix(actives(ReferentielsDesServicesRendus.STATUT).stream()
                .map(valeur -> new VueStatut(valeur.id().valeur().toString(), valeur.libelles().francais(),
                        valeur.attribut(ReferentielsDesServicesRendus.ATTRIBUT_NATURE).orElse(null))).toList(),
                actives(ReferentielsDesServicesRendus.MOTIF).stream()
                        .map(valeur -> new VueMotif(valeur.id().valeur().toString(), valeur.libelles().francais(),
                                valeur.attributVrai(ReferentielsDesServicesRendus.ATTRIBUT_PRECISION_EXIGEE))).toList(),
                vues(ReferentielsDesServicesRendus.TACHE), vues(ReferentielsDeLOrganisation.SERVICE_OFFERT),
                Arrays.stream(NatureDeRealisation.values()).filter(regles.justification()::exige).map(Enum::name)
                        .toList(), vues(ReferentielsDesServicesRendus.MODE_DE_REALISATION));
    }

    private List<VueValeur> vues(String type) {
        return actives(type).stream().map(valeur -> new VueValeur(valeur.id().valeur().toString(),
                valeur.libelles().francais())).toList();
    }

    private List<ValeurDeReferentiel> actives(String type) {
        return referentiel(type).valeurs().stream().filter(ValeurDeReferentiel::active)
                .sorted(Comparator.comparingInt(ValeurDeReferentiel::ordre)).toList();
    }

    /** Le libellé français d'une valeur de référentiel. */
    String libelle(String type, IdentifiantValeur id) {
        return valeur(type, id).libelle();
    }

    private VueValeur valeur(String type, IdentifiantValeur id) {
        return new VueValeur(id.valeur().toString(), referentiel(type).valeur(id).libelles().francais());
    }

    private Referentiel referentiel(String type) {
        return referentiels.computeIfAbsent(type, cle -> acces.sources().referentiels()
                .referentiel(contexte.etablissement(), cle));
    }
}
