package ca.vinaitsolution.telesoin.application.bdd.demande;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.demande.ConsulterLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.GererLesDemandes;
import ca.vinaitsolution.telesoin.application.demande.SourcesDesDemandes;
import ca.vinaitsolution.telesoin.application.demande.VuesDesDemandes.VueDemande;
import ca.vinaitsolution.telesoin.application.doubles.CyclesDeVieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.DemandesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ReferentielsDEssai;
import ca.vinaitsolution.telesoin.application.doubles.SocleOrganisationnelEnMemoire;
import ca.vinaitsolution.telesoin.domain.demande.CycleDeVieDesDemandes;
import ca.vinaitsolution.telesoin.domain.demande.ReferentielsDesDemandes;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.organisation.ReferentielsDeLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Étapes de « Traiter une demande de services selon ses droits » (US-401, CE-01 à CE-04).
 *
 * <p>Les contextes reprennent les permissions des modèles de rôles (ConfigurationRoles) : une
 * permission de transition se lit sur les permissions, jamais sur le nom du rôle.
 */
public class EtapesDuTraitementDesDemandes {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-03-10T15:00:00Z");
    private static final List<String> TRAITEMENT = List.of("demandes.demandes.consulter",
            "demandes.demandes.recevoir", CycleDeVieDesDemandes.PERMISSION, "demandes.orientations.gerer",
            "demandes.listes-d-attente.consulter", "demandes.listes-d-attente.gerer");
    private static final List<String> INSCRIPTION = List.of("demandes.demandes.consulter",
            "demandes.demandes.recevoir", "demandes.listes-d-attente.consulter");
    private static final Map<String, IdentifiantEquipe> EQUIPES = Map.of(
            "Nord", new IdentifiantEquipe(new UUID(7, 1)), "Sud", new IdentifiantEquipe(new UUID(7, 2)));

    private final ReferentielsDEssai referentiels = new ReferentielsDEssai();
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final GererLesDemandes gerer;
    private final ConsulterLesDemandes consulter;
    private IdentifiantUsager usager;
    private VueDemande demande;
    private RuntimeException refus;

    public EtapesDuTraitementDesDemandes() {
        DepotsEnMemoire.Organisation organisation = new DepotsEnMemoire.Organisation();
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPES.get("Nord"), ICI, "CLSC-NORD",
                "Soutien à domicile Nord", Set.of("inf.gagnon")));
        organisation.enregistrerEquipe(Equipe.constituer(EQUIPES.get("Sud"), ICI, "CLSC-SUD",
                "Soutien à domicile Sud", Set.of("inf.cote")));
        CatalogueDesModules modules = CatalogueDesModules.constituer(List.of(
                DescripteurDeModule.declarer("demandes", "1", Set.of(), Set.of("demande"), false)
                        .avecPermissions("demandes.traiter")));
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        CyclesDeVie cycles = new CyclesDeVie(List.of(CycleDeVieDesDemandes.DECLARATION), new CyclesDeVieDEssai(),
                modules, horloge);
        AtomicLong compteur = new AtomicLong();
        SourcesDesDemandes sources = new SourcesDesDemandes(new DemandesEnMemoire.Demandes(), usagers, organisation,
                referentiels.consultation(), cycles, etablissement -> horloge,
                () -> new UUID(0xD, compteur.incrementAndGet()));
        gerer = new GererLesDemandes(sources, new SocleOrganisationnelEnMemoire.Rattachements());
        consulter = new ConsulterLesDemandes(sources);
    }

    @Etantdonné("l'usagère {string} inscrite à l'établissement")
    public void usagereInscrite(String nomComplet) {
        String[] parties = nomComplet.split(" ", 2);
        Usager inscrite = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREL48031212"),
                parties[1], parties[0], LocalDate.of(1948, 3, 12), "418-555-0100", null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT, "agent");
        usagers.enregistrer(inscrite);
        usager = inscrite.identifiant();
    }

    @Etantdonné("une demande reçue par l'inscription pour l'équipe {string}")
    public void demandeRecue(String equipe) {
        demande = gerer.recevoir(inscription(), new GererLesDemandes.CommandeReception(usager.valeur(),
                valeur(ReferentielsDeLOrganisation.SERVICE_OFFERT, "SOINS_INFIRMIERS"), null, null,
                valeur(ReferentielsDesDemandes.PROVENANCE, "CENTRE_HOSPITALIER"),
                valeur(ReferentielsDesDemandes.PRIORITE, "REGULIERE"), null, "Soins de plaie après chirurgie", null,
                EQUIPES.get(equipe).valeur(), MAINTENANT.minus(Duration.ofDays(1))));
    }

    @Quand("l'intervenante emprunte la transition {string}")
    public void intervenanteTransite(String transition) {
        tenter(() -> demande = gerer.transiter(intervenante(), demande.identifiant(), transition, null));
    }

    @Quand("l'inscription emprunte la transition {string}")
    public void inscriptionTransite(String transition) {
        tenter(() -> demande = gerer.transiter(inscription(), demande.identifiant(), transition, null));
    }

    @Quand("une intervenante de l'équipe {string}, limitée à ses équipes, consulte la demande")
    public void horsDeSaPortee(String equipe) {
        ContexteAutorisation limitee = new ContexteAutorisation("inf.cote", ICI, Set.of(), Set.of(),
                Set.copyOf(TRAITEMENT)).avecPortee(Set.copyOf(TRAITEMENT));
        tenter(() -> consulter.consulter(limitee, demande.identifiant()));
    }

    @Alors("la demande est « {word} » de nature {string}")
    public void etatSimple(String libelle, String nature) {
        etat(libelle, nature);
    }

    @Alors("la demande est « {word} {word} {word} » de nature {string}")
    public void etatEnTroisMots(String un, String deux, String trois, String nature) {
        etat(un + " " + deux + " " + trois, nature);
    }

    @Alors("l'inscription ne se voit offrir aucune transition")
    public void aucuneTransition() {
        assertThat(demande.transitions()).isEmpty();
    }

    @Alors("l'accès est refusé")
    public void accesRefuse() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la demande est introuvable")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    private void etat(String libelle, String nature) {
        VueDemande relue = consulter.consulter(intervenante(), demande.identifiant()).demande();
        assertThat(relue.libelleEtat()).isEqualTo(libelle);
        assertThat(relue.nature()).isEqualTo(nature);
    }

    /** Un geste refusé est retenu, non propagé : le scénario vérifie ensuite que rien n'a changé. */
    private void tenter(Runnable geste) {
        try {
            geste.run();
        } catch (AccesRefuse | RessourceIntrouvable refuse) {
            refus = refuse;
        }
    }

    private UUID valeur(String type, String code) {
        return referentiels.valeur(ICI, type, code);
    }

    private static ContexteAutorisation inscription() {
        return new ContexteAutorisation("agent.inscription", ICI, Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION),
                Set.copyOf(INSCRIPTION));
    }

    private static ContexteAutorisation intervenante() {
        return new ContexteAutorisation("inf.gagnon", ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Set.copyOf(TRAITEMENT));
    }
}
