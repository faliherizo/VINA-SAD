package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.ServicesRendusEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.SignatureElectroniqueDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SignaturesSurPlaceDEssai;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.Coordonnees;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * La visite d'hier chez Louise Tremblay, au « 12 rue des Érables » (localisé), assignée à « inf.a »; « pilote » au
 * pilotage de la même équipe; un fournisseur de signature d'essai (ADR-0093) et les paramètres du module, que le
 * scénario règle (ADR-0103). Partagé par les scénarios BDD de l'application. Aujourd'hui : 2 mars 2027, 10 h.
 */
public final class MondeDesPreuvesDeConfirmation {

    public static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    public static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    public static final Instant MAINTENANT = Instant.parse("2027-03-02T15:00:00Z");
    public static final LocalDate HIER = LocalDate.of(2027, 3, 1);
    public static final String LIEU = "12 rue des Érables";
    public static final Coordonnees DOMICILE = new Coordonnees(46.8139, -71.2080);
    public static final String TRACE = "M 10 10 L 20 20 L 30 25 L 40 20 L 50 30 L 60 35";
    private static final IdentifiantEquipe SAD = new IdentifiantEquipe(new UUID(8, 1));

    public final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    public final SignatureElectroniqueDEssai fournisseur = new SignatureElectroniqueDEssai(Clock.fixed(MAINTENANT,
            TORONTO));
    public final List<String> empreintesTransmises = new ArrayList<>();
    public final Map<String, String> parametres = new TreeMap<>();
    /** La signature sur place (ADR-0209), éteinte tant que le scénario ne l'offre pas. */
    public final SignaturesSurPlaceDEssai surPlace = new SignaturesSurPlaceDEssai(MAINTENANT);
    public final ConfirmerLesServicesRendus confirmer;
    public final CorrigerLesServicesRendus corriger;
    public final SignatureSurPlaceDeLUsager signatureSurPlace;
    public final OccurrencePrevue visite;
    private final Map<String, Set<String>> permissions = new java.util.HashMap<>(Map.of(
            "inf.a", Set.of(AccesAuxServicesRendus.CONSULTER, AccesAuxServicesRendus.CONFIRMER,
                    AccesAuxServicesRendus.PROPOSER, AccesAuxServicesRendus.RECUEILLIR_LA_SIGNATURE,
                    AccesAuxServicesRendus.CONFIRMER_PAR_GEOLOCALISATION),
            "pilote", Set.of(AccesAuxServicesRendus.CONSULTER, AccesAuxServicesRendus.SAISIR,
                    AccesAuxServicesRendus.PROPOSER, AccesAuxServicesRendus.APPROUVER,
                    AccesAuxServicesRendus.CONSIGNER_UN_APPEL)));

    public MondeDesPreuvesDeConfirmation() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(SAD, ICI, "UNITE-1", "Équipe SAD", Set.of("inf.a", "pilote")));
        DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
        Usager louise = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                "Tremblay", "Louise", LocalDate.of(1948, 3, 12), "418-555-0100", null), SourceUsager.SAISIE_MANUELLE,
                MAINTENANT, "agent");
        usagers.enregistrer(louise);
        ServicesRendusEnMemoire.Occurrences occurrences = new ServicesRendusEnMemoire.Occurrences();
        AtomicLong compteur = new AtomicLong();
        SourcesDesServicesRendus sources = new SourcesDesServicesRendus(new ServicesRendusEnMemoire.Services(),
                new SourcesDesServicesRendus.Ailleurs(occurrences, new ServicesRendusEnMemoire.Autorisations(),
                        new ServicesRendusEnMemoire.Premieres(), organisation, usagers,
                        new ServicesRendusEnMemoire.Mandats()),
                referentiels.consultation(), etablissement -> Clock.fixed(MAINTENANT, TORONTO),
                () -> new UUID(0xC9, compteur.incrementAndGet()), etablissement -> regles());
        OutilsDesPreuves outils = new OutilsDesPreuves((etablissement, empreinte) -> {
            empreintesTransmises.add(empreinte);
            SceauElectronique sceau = fournisseur.sceller(new EmpreinteDuContenu(empreinte));
            return new SceauDeLaPreuve(sceau.fournisseur(), sceau.empreinte().hex(), sceau.signature(),
                    sceau.horodate(), sceau.scelleLe());
        }, (etablissement, lieu) -> LIEU.equals(lieu) ? Optional.of(DOMICILE) : Optional.empty(), surPlace);
        confirmer = new ConfirmerLesServicesRendus(sources, outils);
        corriger = new CorrigerLesServicesRendus(sources, outils);
        signatureSurPlace = new SignatureSurPlaceDeLUsager(sources, outils);
        Instant depart = HIER.atTime(9, 0).atZone(TORONTO).toInstant();
        visite = occurrences.prevoir(new OccurrencePrevue(UUID.randomUUID(), UUID.randomUUID(), ICI, SAD,
                Optional.of(louise.identifiant()), HIER, new Intervalle(depart, depart.plus(Duration.ofHours(1))), false,
                Set.of("inf.a"), new IdentifiantValeur(valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT,
                "SOINS_INFIRMIERS")), LIEU, Duration.ofHours(1), Optional.empty(), Optional.empty()));
    }

    /** Les règles lues des paramètres du module, comme en production. */
    public ReglesDesServicesRendus regles() {
        return ReglesDesServicesRendusDeLEtablissement.lire(new ConfigurationDeModule(
                new CleDeModule(ReglesDesServicesRendusDeLEtablissement.MODULE), new TreeMap<>(parametres)));
    }

    public ContexteAutorisation personne(String qui) {
        Role role = "pilote".equals(qui) ? Role.ROLE_TS_PILOTAGE : Role.ROLE_TS_INTERVENANT;
        return new ContexteAutorisation(qui, ICI, Set.of(), EnumSet.of(role), permissions.get(qui));
    }

    /** Retire une permission à la personne. */
    public void retirer(String qui, String permission) {
        Set<String> restantes = new java.util.HashSet<>(permissions.get(qui));
        restantes.remove(permission);
        permissions.put(qui, Set.copyOf(restantes));
    }

    public UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }
}
