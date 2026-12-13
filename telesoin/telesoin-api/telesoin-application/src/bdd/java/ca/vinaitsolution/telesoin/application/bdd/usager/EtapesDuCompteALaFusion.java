package ca.vinaitsolution.telesoin.application.bdd.usager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.CompteEtFusionEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.ContinuiteEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.DepotsEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.InterfacesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.MessagerieDEssai;
import ca.vinaitsolution.telesoin.application.doubles.TypesDeBeneficiaireDEssai;
import ca.vinaitsolution.telesoin.application.identite.ConsulterSesAvis;
import ca.vinaitsolution.telesoin.application.usager.AdresseDActivation;
import ca.vinaitsolution.telesoin.application.usager.AvisDeFusionParCourriel;
import ca.vinaitsolution.telesoin.application.usager.ComptesALaFusion;
import ca.vinaitsolution.telesoin.application.usager.ConsentementsALaFusion;
import ca.vinaitsolution.telesoin.application.usager.ConsequencesDeLaFusionSurLesAcces;
import ca.vinaitsolution.telesoin.application.usager.DossierEnVigueurParLesFusions;
import ca.vinaitsolution.telesoin.application.usager.GererLesDoublonsDUsagers;
import ca.vinaitsolution.telesoin.application.usager.LectureDuReseauDesFusions;
import ca.vinaitsolution.telesoin.domain.consentement.Consentement;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.AvisAuCompte;
import ca.vinaitsolution.telesoin.domain.identite.AvisIntrouvable;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.SourceUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Étapes de « Compte de l'usager et fusion de dossiers » (US-647, CE-01 à CE-07). */
public class EtapesDuCompteALaFusion {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-12-12T15:00:00Z");
    private static final String ORIGINE = "https://telesoin.exemple";

    private final Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
    private final DepotsEnMemoire.Usagers usagers = new DepotsEnMemoire.Usagers();
    private final DepotsEnMemoire.Comptes comptes = new DepotsEnMemoire.Comptes();
    private final DepotsEnMemoire.Consentements consentements = new DepotsEnMemoire.Consentements();
    private final InterfacesEnMemoire.Doublons doublons = new InterfacesEnMemoire.Doublons();
    private final CompteEtFusionEnMemoire.Suspensions suspensions = new CompteEtFusionEnMemoire.Suspensions();
    private final CompteEtFusionEnMemoire.Avis avis = new CompteEtFusionEnMemoire.Avis();
    private final MessagerieDEssai courriels = new MessagerieDEssai(CanalDeRemise.COURRIEL);
    private final LectureDuReseauDesFusions reseau = new LectureDuReseauDesFusions(doublons);
    private final ConsentementsALaFusion consentementsALaFusion = new ConsentementsALaFusion(consentements,
            new CompteEtFusionEnMemoire.Reports(), horloge, UUID::randomUUID);
    private final GererLesDoublonsDUsagers file = new GererLesDoublonsDUsagers(doublons, usagers, horloge,
            new GererLesDoublonsDUsagers.Suites(new ConsequencesDeLaFusionSurLesAcces(reseau,
                    new ComptesALaFusion(new ComptesALaFusion.Sources(comptes, suspensions, avis, usagers),
                            new AvisDeFusionParCourriel(courriels, new AdresseDActivation(ORIGINE),
                                    etablissement -> Optional.empty()), horloge, UUID::randomUUID),
                    consentementsALaFusion), new ContinuiteEnMemoire.Transaction()::executer));
    private final ConsulterSesAvis sesAvis = new ConsulterSesAvis(avis, horloge);
    private final Map<String, IdentifiantUsager> dossiers = new HashMap<>();
    private UUID derniereFusion;
    private GererLesDoublonsDUsagers.VueDoublon decision;

    private static ContexteAutorisation commise() {
        return new ContexteAutorisation("commise.inscription", ICI, Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION));
    }

    private IdentifiantUsager inscrire(String nom) {
        Usager fiche = Usager.inscrire(ICI, new Usager.Identite(new NumeroAssuranceMaladie("TREM48553112"),
                "Tremblay", "Rita", LocalDate.of(1948, 5, 31), null, null),
                SourceUsager.SAISIE_MANUELLE, MAINTENANT.minusSeconds(86_400), "inscription");
        usagers.enregistrer(fiche);
        dossiers.put(nom, fiche.identifiant());
        return fiche.identifiant();
    }

    private IdentifiantUsager dossier(String nom) {
        return dossiers.get(nom);
    }

    private List<String> prochesActifs(String nom) {
        return consentements.deLUsager(commise(), dossier(nom)).stream()
                .filter(consentement -> consentement.estActifA(MAINTENANT)).map(Consentement::beneficiaire).sorted()
                .toList();
    }

    private long avisDe(String compte, String nature) {
        return avis.contenu.stream().filter(un -> un.compte().equals(compte))
                .filter(un -> un.nature().name().equals(nature)).count();
    }

    @Etantdonné("deux dossiers de Rita : {string} et {string}")
    public void deuxDossiers(String conserve, String verse) {
        inscrire(conserve);
        inscrire(verse);
    }

    @Etantdonné("un troisième dossier de Rita : {string}")
    public void troisiemeDossier(String nom) {
        inscrire(nom);
    }

    @Etantdonné("le compte {string} du dossier {string}")
    public void compte(String connexion, String nom) {
        comptes.enregistrer(CompteUtilisateur.ouvrir(new CompteUtilisateur.Ouverture(connexion,
                dossier(nom).toString(), ICI, "Rita Tremblay", Set.of(Role.ROLE_TS_USAGER), "empreinte", false),
                MAINTENANT.minusSeconds(3_600)));
    }

    @Etantdonné("la fiche {string} qui porte le courriel {string}")
    public void courrielDeLaFiche(String nom, String courriel) {
        Usager fiche = usagers.parIdentifiant(commise(), dossier(nom)).orElseThrow();
        fiche.decrire(new Usager.Identite(fiche.nam(), fiche.nom(), fiche.prenom(), fiche.dateDeNaissance(), null,
                courriel), SourceUsager.SAISIE_MANUELLE, MAINTENANT);
        usagers.enregistrer(fiche);
    }

    @Etantdonné("le dossier {string} qui consent à {string}")
    public void consent(String nom, String proche) {
        consentements.enregistrer(Consentement.accorder(dossier(nom), ICI, new Consentement.Beneficiaire(proche,
                TypesDeBeneficiaireDEssai.PROCHE_AIDANT, PorteeConsentement.consultationSeule()),
                MAINTENANT.minusSeconds(7_200), "infirmiere"));
    }

    @Etantdonné("l'usager révoque {string} au dossier {string}")
    public void revoque(String proche, String nom) {
        Consentement actif = consentements.deLUsager(commise(), dossier(nom)).stream()
                .filter(consentement -> consentement.beneficiaire().equals(proche))
                .filter(consentement -> consentement.estActifA(MAINTENANT)).findFirst().orElseThrow();
        actif.revoquer("Retiré par l'usager", MAINTENANT);
        consentements.enregistrer(actif);
    }

    @Quand("la commise fusionne {string} dans {string}")
    public void fusionne(String verse, String conserve) {
        derniereFusion = UUID.randomUUID();
        doublons.signaler(new DoublonDUsagers(derniereFusion, ICI, dossier(conserve), dossier(verse),
                DoublonDUsagers.Origine.FUSION_A40, Optional.empty(), MAINTENANT.minusSeconds(600), List.of()));
        decision = file.fusionner(commise(), derniereFusion, "Même personne");
    }

    @Quand("la commise annule la fusion, deux fois")
    public void annuleDeuxFois() {
        decision = file.annuler(commise(), derniereFusion, "Deux personnes");
        consentementsALaFusion.retablir(commise(), derniereFusion);
    }

    @Quand("le compte {string} prend connaissance de ses avis")
    public void prendConnaissance(String compte) {
        sesAvis.nonLus(commise(), compte).forEach(vue ->
                sesAvis.prendreConnaissance(commise(), compte, UUID.fromString(vue.identifiant())));
    }

    @Alors("l'effet sur les comptes est {string}")
    public void effet(String attendu) {
        assertThat(decision.effet().surLesComptes()).isEqualTo(attendu);
    }

    @Alors("la session du compte {string} s'ouvre au dossier {string}")
    public void session(String connexion, String nom) {
        String metier = comptes.parIdentifiantDeConnexion(connexion).orElseThrow().identifiantMetier();
        assertThat(new DossierEnVigueurParLesFusions(reseau).enVigueur(ICI, metier)).isEqualTo(dossier(nom).toString());
    }

    @Alors("le compte {string} a l'avis {string}")
    public void aLAvis(String compte, String nature) {
        assertThat(avisDe(compte, nature)).isPositive();
    }

    @Alors("le compte {string} a l'avis {string} une seule fois")
    public void aLAvisUneFois(String compte, String nature) {
        assertThat(avisDe(compte, nature)).isEqualTo(1);
    }

    @Alors("le compte {string} est suspendu pour {string}")
    public void suspendu(String compte, String motif) {
        assertThat(comptes.parIdentifiantDeConnexion(compte).orElseThrow().estActif()).isFalse();
        assertThat(suspensions.contenu).singleElement().satisfies(suspension -> {
            assertThat(suspension.compte()).isEqualTo(compte);
            assertThat(suspension.motif()).isEqualTo(MotifDeSuspension.valueOf(motif));
        });
    }

    @Alors("le compte {string} est actif")
    public void actif(String compte) {
        assertThat(comptes.parIdentifiantDeConnexion(compte).orElseThrow().estActif()).isTrue();
    }

    @Alors("un courriel part à {string} avec le seul lien de connexion")
    public void courriel(String destinataire) {
        assertThat(courriels.remis).singleElement().satisfies(message -> {
            assertThat(message.destinataire()).isEqualTo(destinataire);
            assertThat(message.part()).isEqualTo(PartDeLInvitation.AVIS_DE_FUSION);
            assertThat(message.valeur()).isEqualTo(ORIGINE + "/connexion");
        });
    }

    @Alors("{int} consentements sont reportés")
    public void reportes(int nombre) {
        assertThat(decision.effet().consentementsReportes()).isEqualTo(nombre);
    }

    @Alors("les proches actifs du dossier {string} sont {string}")
    public void prochesActifs(String nom, String proches) {
        assertThat(prochesActifs(nom)).containsExactly(proches.split(", "));
    }

    @Alors("le dossier {string} n'a plus de proche actif")
    public void aucunProche(String nom) {
        assertThat(prochesActifs(nom)).isEmpty();
    }

    @Alors("le compte {string} n'a plus d'avis non lu")
    public void plusDAvis(String compte) {
        assertThat(sesAvis.nonLus(commise(), compte)).isEmpty();
    }

    @Alors("l'avis du compte {string} est introuvable pour le compte {string}")
    public void introuvable(String compte, String autre) {
        AvisAuCompte sien = avis.contenu.stream().filter(un -> un.compte().equals(compte)).findFirst().orElseThrow();
        assertThatThrownBy(() -> sesAvis.prendreConnaissance(commise(), autre, sien.identifiant()))
                .isInstanceOf(AvisIntrouvable.class);
    }
}
