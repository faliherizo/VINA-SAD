package ca.vinaitsolution.telesoin.application.partenaire;

import static ca.vinaitsolution.telesoin.application.partenaire.MondeDesPartenaires.ICI;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.doubles.PlansPartagesEnMemoire;
import ca.vinaitsolution.telesoin.application.doubles.PlansPourLesPartenairesDEssai;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeAcces;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeNomination;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VueNomination;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePartenairesDuPlan;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanAuPortail;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanPartage;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementManquant;
import ca.vinaitsolution.telesoin.domain.consentement.ConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.TraitementSoumisAuConsentement;
import ca.vinaitsolution.telesoin.application.doubles.ConsentementsParFinaliteDEssai;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.Avancement;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.ElementDuContenu;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.PlanDecrit;
import ca.vinaitsolution.telesoin.domain.partenaire.PlansPourLesPartenaires.Porteurs;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.RenseignementDuDossier;
import java.time.Duration;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Addenda 1, Q18 (critères 4.2 et 8.2; ADR-0178) : l'équipe nomme des partenaires externes au PSI et leur ouvre le plan
 * en lecture seule; le partenaire le lit depuis son portail, sans rien d'autre du dossier, et chaque lecture se voit
 * à l'établissement. Refus par défaut à chaque pas.
 */
@DisplayName("Plans partagés avec les partenaires nommés (addenda 1, Q18)")
class PlansPartagesApplicationTest {

    private static final String JULIE = MondeDesPartenaires.JULIE;
    private static final LocalDate DANS_UN_MOIS = MondeDesPartenaires.AUJOURDHUI.plusDays(30);

    private MondeDesPartenaires monde;
    private PlansPartagesEnMemoire depot;
    private PlansPourLesPartenairesDEssai plans;
    private PartagerLesPlans partager;
    private LireLesPlansPartages lire;
    private PartenairesDesPlansAuDossier auDossier;
    private UUID eesad;
    private PlanDecrit psi;
    private ElementDuContenu hygiene;
    private ElementDuContenu repas;

    /** L'intervenante Gagnon, qui rédige et consulte les plans. */
    private static ContexteAutorisation redactrice() {
        return avec("inf.gagnon", PlansPourLesPartenairesDEssai.REDIGER, PlansPourLesPartenairesDEssai.CONSULTER);
    }

    private static ContexteAutorisation avec(String compte, String... plans) {
        return new ContexteAutorisation(compte, ICI, Set.of(), Set.of(Role.ROLE_TS_INTERVENANT),
                Stream.concat(MondeDesPartenaires.INTERNES.stream(), Stream.of(plans)).collect(Collectors.toSet()));
    }

    @BeforeEach
    void etablissement() {
        monde = new MondeDesPartenaires();
        depot = new PlansPartagesEnMemoire();
        plans = new PlansPourLesPartenairesDEssai();
        partager = new PartagerLesPlans(monde.sources, depot, plans);
        lire = new LireLesPlansPartages(monde.sources, depot, plans);
        auDossier = new PartenairesDesPlansAuDossier(monde.sources, depot, plans);
        eesad = monde.partenaireAvecEntente("EÉSAD de la Côte", "EESAD");
        monde.rattacher(eesad, JULIE);
        psi = plans.plan(monde.louise, "Plan de services individualisé (PSI)", "PSI de Louise", true);
        hygiene = element("Hygiène assurée", List.of("EÉSAD de la Côte"));
        repas = element("Repas livrés", List.of("Popote roulante"));
        plans.enVigueur(psi, 2, List.of(hygiene, repas));
    }

    private static ElementDuContenu element(String objectif, List<String> partenaires) {
        return new ElementDuContenu(UUID.randomUUID(), "Autonomie", objectif, "Visites hebdomadaires",
                new Porteurs(partenaires.stream().map(nom -> "Partenaire : " + nom).toList(), partenaires),
                new Avancement(Optional.of(LocalDate.of(2027, 6, 1)), "Actif", Optional.of("Autonome")));
    }

    private VuePartenairesDuPlan nommer(UUID partenaire, String personneRessource) {
        return partager.nommer(redactrice(), monde.louise, psi.plan().toString(),
                new CommandeNomination(partenaire.toString(), "Aide à l'hygiène", personneRessource));
    }

    private VuePartenairesDuPlan accorder(VuePartenairesDuPlan vue, String portee) {
        return partager.accorder(redactrice(), monde.louise, psi.plan().toString(),
                vue.nominations().getLast().identifiant(), new CommandeAcces(portee, DANS_UN_MOIS));
    }

    private String accesOuvert() {
        return lire.auPortail(MondeDesPartenaires.duPartenaire(JULIE)).getFirst().acces();
    }

    @Nested
    @DisplayName("côté établissement")
    class CoteEtablissement {

        @Test
        @DisplayName("nommer un partenaire du répertoire au PSI, avec son rôle; il quitte la liste des possibles")
        void nommerAuPsi() {
            VuePartenairesDuPlan avant = partager.duPlan(redactrice(), monde.louise, psi.plan().toString());
            assertThat(avant.plan().admetDesPartenaires()).isTrue();
            assertThat(avant.plan().usagerAdmetLePartage()).isTrue();
            assertThat(avant.possibles()).extracting(VuesDesPlansPartages.VuePartenairePossible::nom)
                    .containsExactly("EÉSAD de la Côte");
            assertThat(avant.possibles().getFirst().comptes()).containsExactly(JULIE);
            assertThat(avant.possibles().getFirst().regles().ouvreLesPlans()).isTrue();
            assertThat(avant.dureeMaximaleEnJours()).isEqualTo(365);

            VuePartenairesDuPlan apres = nommer(eesad, JULIE);

            VueNomination nommee = apres.nominations().getFirst();
            assertThat(nommee.partenaire().libelle()).isEqualTo("EÉSAD de la Côte");
            assertThat(nommee.type().libelle()).isNotBlank();
            assertThat(nommee.role()).isEqualTo("Aide à l'hygiène");
            assertThat(nommee.personneRessource()).isEqualTo(JULIE);
            assertThat(nommee.nommePar()).isEqualTo("inf.gagnon");
            assertThat(nommee.retrait()).isNull();
            assertThat(nommee.acces()).isEmpty();
            assertThat(apres.possibles()).isEmpty();
            assertThatThrownBy(() -> nommer(eesad, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà nommé");
        }

        @Test
        @DisplayName("un plan d'un type non intersectoriel ne nomme aucun partenaire — l'attribut du type décide")
        void typeNonIntersectoriel() {
            PlanDecrit pi = plans.plan(monde.louise, "Plan d'intervention (PI)", "PI de Louise", false);

            assertThatThrownBy(() -> partager.nommer(redactrice(), monde.louise, pi.plan().toString(),
                    new CommandeNomination(eesad.toString(), "Rôle", null))).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Un Plan d'intervention (PI) n'engage pas de partenaire");
            VuePartenairesDuPlan vue = partager.duPlan(redactrice(), monde.louise, pi.plan().toString());
            assertThat(vue.plan().admetDesPartenaires()).isFalse();
            assertThat(vue.possibles()).isEmpty();
        }

        @Test
        @DisplayName("refuse un partenaire suspendu, inconnu, ou une personne-ressource qui ne lui est pas rattachée")
        void refusDeNomination() {
            UUID suspendu = monde.partenaireAvecEntente("Résidence suspendue", "RPA");
            monde.repertoire.modifier(MondeDesPartenaires.pilote(), suspendu.toString(),
                    monde.fiche("Résidence suspendue", "RPA", "SUSPENDU", "Vérification"));

            assertThatThrownBy(() -> nommer(suspendu, null)).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'est pas actif");
            assertThatThrownBy(() -> nommer(UUID.randomUUID(), null)).isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> nommer(eesad, "eesad.inconnu")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("compte rattaché à ce partenaire");
            assertThat(partager.duPlan(redactrice(), monde.louise, psi.plan().toString()).possibles())
                    .extracting(VuesDesPlansPartages.VuePartenairePossible::nom).containsExactly("EÉSAD de la Côte");
        }

        @Test
        @DisplayName("refus par défaut : sans les permissions des plans, plan inconnu, d'un autre usager ou mal formé")
        void refusParDefaut() {
            ContexteAutorisation lectrice = avec("inf.cote", PlansPourLesPartenairesDEssai.CONSULTER);

            assertThatThrownBy(() -> partager.nommer(lectrice, monde.louise, psi.plan().toString(),
                    new CommandeNomination(eesad.toString(), "Rôle", null))).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> partager.duPlan(avec("inf.cote"), monde.louise, psi.plan().toString()))
                    .isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> partager.duPlan(redactrice(), monde.marc, psi.plan().toString()))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Plan introuvable pour cet usager.");
            assertThatThrownBy(() -> partager.duPlan(redactrice(), monde.louise, UUID.randomUUID().toString()))
                    .isInstanceOf(RessourceIntrouvable.class);
            assertThatThrownBy(() -> partager.duPlan(redactrice(), monde.louise, "pas-un-plan"))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Plan introuvable pour cet usager.");
            assertThatThrownBy(() -> partager.duPlan(redactrice(), monde.louise, null))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("ouvrir l'accès en lecture seule, borné par une date de fin; un seul accès en vigueur à la fois")
        void ouvrirLAcces() {
            VuePartenairesDuPlan vue = accorder(nommer(eesad, null), "ELEMENTS_QUI_LE_CONCERNENT");

            VuesDesPlansPartages.VueAcces ouvert = vue.nominations().getFirst().acces().getFirst();
            assertThat(ouvert.etat()).isEqualTo("EN_VIGUEUR");
            assertThat(ouvert.portee()).isEqualTo("ELEMENTS_QUI_LE_CONCERNENT");
            assertThat(ouvert.jusquAu()).isEqualTo(DANS_UN_MOIS);
            assertThat(ouvert.accordePar()).isEqualTo("inf.gagnon");
            assertThat(ouvert.retrait()).isNull();
            assertThatThrownBy(() -> accorder(vue, "PLAN_COMPLET")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà un accès en vigueur");
            assertThatThrownBy(() -> accorder(vue, "TOUT")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("Choisissez la portée");
            assertThatThrownBy(() -> accorder(vue, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("les règles du type du partenaire décident : sans lecture des plans, ou sans le plan complet, refus")
        void reglesDuType() {
            VuePartenairesDuPlan vue = nommer(eesad, null);
            ReglesDuTypeDePartenaire ouvertes = MondeDesPartenaires.reglesOuvertes(EnumSet.allOf(FonctionDuPortail.class));
            monde.regler("EESAD", new ReglesDuTypeDePartenaire(ouvertes.fonctions(),
                    EnumSet.complementOf(EnumSet.of(RenseignementDuDossier.PLAN_COMPLET)), ouvertes.piecesVisibles(),
                    ouvertes.piecesDeposables(), Optional.empty(), false, ouvertes.plages(), Optional.empty(), true));

            assertThatThrownBy(() -> accorder(vue, "PLAN_COMPLET")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("« plan complet » ne lui est pas permise");
            VueNomination relue = partager.duPlan(redactrice(), monde.louise, psi.plan().toString()).nominations()
                    .getFirst();
            assertThat(relue.regles().ouvreLesPlans()).isTrue();
            assertThat(relue.regles().montreLePlanComplet()).isFalse();

            monde.regler("EESAD", MondeDesPartenaires.reglesOuvertes(EnumSet.of(FonctionDuPortail.ORIENTATIONS)));
            assertThatThrownBy(() -> accorder(vue, "ELEMENTS_QUI_LE_CONCERNENT")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("n'ouvre pas la lecture des plans");
        }

        @Test
        @DisplayName("l'usager qui refuse le partage avec les partenaires bloque l'accès, pas la nomination")
        void consentement() {
            PlanDecrit deMarc = plans.plan(monde.marc, "PSI", "PSI de Marc", true);
            VuePartenairesDuPlan vue = partager.nommer(redactrice(), monde.marc, deMarc.plan().toString(),
                    new CommandeNomination(eesad.toString(), "Aide", null));

            assertThat(vue.plan().usagerAdmetLePartage()).isFalse();
            assertThatThrownBy(() -> partager.accorder(redactrice(), monde.marc, deMarc.plan().toString(),
                    vue.nominations().getFirst().identifiant(), new CommandeAcces("PLAN_COMPLET", DANS_UN_MOIS)))
                    .isInstanceOf(ConsentementManquant.class);
        }

        @Test
        @DisplayName("retirer le partenaire du plan retire avec lui ses accès ouverts, pour le même motif")
        void retirerLaNomination() {
            VuePartenairesDuPlan vue = accorder(nommer(eesad, null), "PLAN_COMPLET");

            VuePartenairesDuPlan apres = partager.retirerLaNomination(redactrice(), monde.louise,
                    psi.plan().toString(), vue.nominations().getFirst().identifiant(), "Fin du service");

            VueNomination retiree = apres.nominations().getFirst();
            assertThat(retiree.retrait().motif()).isEqualTo("Fin du service");
            assertThat(retiree.acces().getFirst().etat()).isEqualTo("RETIRE");
            assertThat(retiree.acces().getFirst().retrait().par()).isEqualTo("inf.gagnon");
            assertThat(apres.possibles()).extracting(VuesDesPlansPartages.VuePartenairePossible::nom)
                    .as("nommable de nouveau").containsExactly("EÉSAD de la Côte");
            assertThatThrownBy(() -> accorder(apres, "PLAN_COMPLET")).isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("nommez-le de nouveau");
            assertThatThrownBy(() -> partager.retirerLaNomination(redactrice(), monde.louise, psi.plan().toString(),
                    UUID.randomUUID().toString(), "x")).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessage("Partenaire introuvable à ce plan.");
        }

        @Test
        @DisplayName("retirer l'accès, motivé; un accès d'un autre plan ou inconnu reste introuvable")
        void retirerLAcces() {
            VuePartenairesDuPlan vue = accorder(nommer(eesad, null), "PLAN_COMPLET");
            String acces = vue.nominations().getFirst().acces().getFirst().identifiant();
            PlanDecrit autre = plans.plan(monde.louise, "PSI", "Autre PSI", true);

            assertThatThrownBy(() -> partager.retirerLAcces(redactrice(), monde.louise, autre.plan().toString(),
                    acces, "x")).isInstanceOf(RessourceIntrouvable.class).hasMessage("Accès au plan introuvable.");
            VuePartenairesDuPlan apres = partager.retirerLAcces(redactrice(), monde.louise, psi.plan().toString(),
                    acces, "Lecture terminée");
            assertThat(apres.nominations().getFirst().acces().getFirst().etat()).isEqualTo("RETIRE");
            assertThatThrownBy(() -> partager.retirerLAcces(redactrice(), monde.louise, psi.plan().toString(), acces,
                    "encore")).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("déjà retiré");
            assertThat(accorder(apres, "ELEMENTS_QUI_LE_CONCERNENT").nominations().getFirst().acces())
                    .extracting(VuesDesPlansPartages.VueAcces::etat).containsExactly("RETIRE", "EN_VIGUEUR");
        }

        @Test
        @DisplayName("un accès échu le reste à l'écran, et un nouveau s'accorde")
        void echu() {
            accorder(nommer(eesad, null), "PLAN_COMPLET");
            monde.avancer(Duration.ofDays(31));

            VuePartenairesDuPlan vue = partager.duPlan(redactrice(), monde.louise, psi.plan().toString());
            assertThat(vue.nominations().getFirst().acces().getFirst().etat()).isEqualTo("ECHU");
        }

        @Test
        @DisplayName("un partenaire absent du répertoire se nomme encore, ses règles fermées; sa lecture aussi")
        void partenaireAbsent() {
            UUID inconnu = UUID.randomUUID();
            depot.nommer(new PartenaireAuPlan(UUID.randomUUID(), ICI, new PlanVise(psi.plan(), monde.louise),
                    new PartenaireAuPlan.Engagement(inconnu, "Rôle", Optional.empty()),
                    new InscriptionAuPlan("inf.a", monde.maintenant()), Optional.empty()));
            depot.consigner(new ConsultationDuPlanPartage(UUID.randomUUID(), ICI, UUID.randomUUID(),
                    new PlanVise(psi.plan(), monde.louise), "x", monde.maintenant(), 1));

            VuePartenairesDuPlan vue = partager.duPlan(redactrice(), monde.louise, psi.plan().toString());
            VueNomination nommee = vue.nominations().getFirst();
            assertThat(nommee.partenaire().libelle()).isEqualTo("Partenaire retiré du répertoire");
            assertThat(nommee.type()).isNull();
            assertThat(nommee.regles().ouvreLesPlans()).isFalse();
            assertThat(vue.consultations().getFirst().partenaire()).isEqualTo("Partenaire retiré du répertoire");
        }
    }

    @Nested
    @DisplayName("au portail du partenaire, en lecture seule")
    class AuPortail {

        @Test
        @DisplayName("le compte rattaché voit le plan, en lit la version en vigueur — ses éléments — et la lecture se voit")
        void lireAuPortail() {
            accorder(nommer(eesad, null), "ELEMENTS_QUI_LE_CONCERNENT");

            List<VuePlanAuPortail> liste = lire.auPortail(MondeDesPartenaires.duPartenaire(JULIE));
            assertThat(liste).hasSize(1);
            assertThat(liste.getFirst().titre()).isEqualTo("PSI de Louise");
            assertThat(liste.getFirst().usager()).isEqualTo("Tremblay, Louise");
            assertThat(liste.getFirst().role()).isEqualTo("Aide à l'hygiène");
            assertThat(liste.getFirst().portee()).isEqualTo("ELEMENTS_QUI_LE_CONCERNENT");

            VuePlanPartage lu = lire.lire(MondeDesPartenaires.duPartenaire(JULIE), liste.getFirst().acces());
            assertThat(lu.version()).isEqualTo(2);
            assertThat(lu.planComplet()).isFalse();
            assertThat(lu.elements()).extracting(VuesDesPlansPartages.VueElementPartage::objectif)
                    .containsExactly("Hygiène assurée");
            assertThat(lu.elements().getFirst().echeance()).isEqualTo(LocalDate.of(2027, 6, 1));
            assertThat(lu.elements().getFirst().resultatAttendu()).isEqualTo("Autonome");

            VuePartenairesDuPlan vue = partager.duPlan(redactrice(), monde.louise, psi.plan().toString());
            assertThat(vue.consultations()).hasSize(1);
            assertThat(vue.consultations().getFirst().compte()).isEqualTo(JULIE);
            assertThat(vue.consultations().getFirst().partenaire()).isEqualTo("EÉSAD de la Côte");
            assertThat(vue.consultations().getFirst().version()).isEqualTo(2);
        }

        @Test
        @DisplayName("le plan complet, si l'accès le dit et que le type le montre")
        void planComplet() {
            accorder(nommer(eesad, null), "PLAN_COMPLET");

            VuePlanPartage lu = lire.lire(MondeDesPartenaires.duPartenaire(JULIE), accesOuvert());
            assertThat(lu.planComplet()).isTrue();
            assertThat(lu.elements()).hasSize(2);
            assertThat(lu.elements().get(1).echeance()).isEqualTo(LocalDate.of(2027, 6, 1));
        }

        @Test
        @DisplayName("sans la personne-ressource, un autre compte du partenaire ne voit rien")
        void personneRessource() {
            monde.rattacher(eesad, "eesad.paul");
            accorder(nommer(eesad, "eesad.paul"), "PLAN_COMPLET");

            assertThat(lire.auPortail(MondeDesPartenaires.duPartenaire(JULIE))).isEmpty();
            assertThat(lire.auPortail(MondeDesPartenaires.duPartenaire("eesad.paul"))).hasSize(1);
        }

        @Test
        @DisplayName("un autre partenaire ne trouve pas le plan, qu'il existe ou non : aucune fuite d'existence")
        void autrePartenaire() {
            accorder(nommer(eesad, null), "PLAN_COMPLET");
            String acces = accesOuvert();
            UUID autre = monde.partenaireAvecEntente("Autre EÉSAD", "EESAD");
            monde.rattacher(autre, "autre.lea");

            assertThat(lire.auPortail(MondeDesPartenaires.duPartenaire("autre.lea"))).isEmpty();
            assertThatThrownBy(() -> lire.lire(MondeDesPartenaires.duPartenaire("autre.lea"), acces))
                    .isInstanceOf(RessourceIntrouvable.class).hasMessage("Plan partagé introuvable.");
            assertThatThrownBy(() -> lire.lire(MondeDesPartenaires.duPartenaire("autre.lea"),
                    UUID.randomUUID().toString())).isInstanceOf(RessourceIntrouvable.class)
                    .hasMessage("Plan partagé introuvable.");
        }

        @Test
        @DisplayName("refus par défaut : accès retiré, échu, nomination retirée ou usager qui retire son accord")
        void fermetures() {
            VuePartenairesDuPlan vue = accorder(nommer(eesad, null), "PLAN_COMPLET");
            String acces = accesOuvert();
            ConsentementsParFinalite avant = monde.consentementsEnVigueur;

            monde.consentementsEnVigueur = ConsentementsParFinaliteDEssai.refuse(
                    TraitementSoumisAuConsentement.PARTENAIRES, monde.louise);
            assertThat(lire.auPortail(MondeDesPartenaires.duPartenaire(JULIE))).as("consentement retiré").isEmpty();
            monde.consentementsEnVigueur = avant;

            monde.avancer(Duration.ofDays(31));
            assertThatThrownBy(() -> lire.lire(MondeDesPartenaires.duPartenaire(JULIE), acces)).as("échu")
                    .isInstanceOf(RessourceIntrouvable.class);
            monde.avancer(Duration.ofDays(-31));

            partager.retirerLaNomination(redactrice(), monde.louise, psi.plan().toString(),
                    vue.nominations().getFirst().identifiant(), "Fin");
            assertThat(lire.auPortail(MondeDesPartenaires.duPartenaire(JULIE))).as("retiré").isEmpty();
        }

        @Test
        @DisplayName("un plan sans version en vigueur, ou retiré du dossier, reste introuvable")
        void sansVersion() {
            PlanDecrit nouveau = plans.plan(monde.louise, "PSI", "PSI à venir", true);
            VuePartenairesDuPlan vue = partager.nommer(redactrice(), monde.louise, nouveau.plan().toString(),
                    new CommandeNomination(eesad.toString(), "Aide", null));
            partager.accorder(redactrice(), monde.louise, nouveau.plan().toString(),
                    vue.nominations().getFirst().identifiant(), new CommandeAcces("PLAN_COMPLET", DANS_UN_MOIS));

            assertThatThrownBy(() -> lire.lire(MondeDesPartenaires.duPartenaire(JULIE), accesOuvert()))
                    .isInstanceOf(RessourceIntrouvable.class);
        }

        @Test
        @DisplayName("un type qui n'ouvre pas les plans partagés ferme la fonction, comme toute autre (ADR-0141)")
        void fonctionFermee() {
            accorder(nommer(eesad, null), "PLAN_COMPLET");
            monde.regler("EESAD", MondeDesPartenaires.reglesOuvertes(EnumSet.of(FonctionDuPortail.ORIENTATIONS)));

            assertThatThrownBy(() -> lire.auPortail(MondeDesPartenaires.duPartenaire(JULIE)))
                    .isInstanceOf(AccesRefuse.class).hasMessageContaining("PLANS_PARTAGES");
            assertThatThrownBy(() -> lire.lire(MondeDesPartenaires.duPartenaire(JULIE), UUID.randomUUID().toString()))
                    .isInstanceOf(AccesRefuse.class);
        }

        @Test
        @DisplayName("un intervenant n'entre pas au portail des plans partagés")
        void intervenant() {
            assertThatThrownBy(() -> lire.auPortail(redactrice())).isInstanceOf(AccesRefuse.class);
            assertThatThrownBy(() -> lire.lire(redactrice(), UUID.randomUUID().toString()))
                    .isInstanceOf(AccesRefuse.class);
        }
    }

    @Nested
    @DisplayName("au dossier de l'usager")
    class AuDossier {

        @Test
        @DisplayName("nomination, accès, lecture et retraits rejoignent la rubrique des plans, sous les droits des plans")
        void chronologie() {
            VuePartenairesDuPlan vue = accorder(nommer(eesad, null), "PLAN_COMPLET");
            lire.lire(MondeDesPartenaires.duPartenaire(JULIE), accesOuvert());
            partager.retirerLaNomination(redactrice(), monde.louise, psi.plan().toString(),
                    vue.nominations().getFirst().identifiant(), "Fin du service");

            List<ElementDeChronologie> elements = auDossier.elements(redactrice(), monde.louise);

            assertThat(auDossier.module().valeur()).isEqualTo("partenaires");
            assertThat(auDossier.rubriques()).containsExactly(RubriqueDuDossier.PLAN_D_INTERVENTION);
            assertThat(elements).extracting(element -> element.contenu().detail()).contains(
                    "Partenaire nommé au plan : EÉSAD de la Côte — Aide à l'hygiène",
                    "Partenaire retiré du plan : EÉSAD de la Côte — motif : Fin du service",
                    "Accès en lecture seule ouvert à EÉSAD de la Côte jusqu'au " + DANS_UN_MOIS + " : le plan complet",
                    "Accès au plan retiré à EÉSAD de la Côte — motif : Fin du service",
                    "Plan lu au portail par EÉSAD de la Côte (eesad.julie), version 2");
            assertThat(elements).allSatisfy(element -> assertThat(element.contenu().titre())
                    .isEqualTo("PSI de Louise — partenaires"));
            assertThat(auDossier.elements(avec("inf.cote"), monde.louise)).as("sans droit sur les plans").isEmpty();
            assertThat(auDossier.estLisible(avec("inf.cote"), monde.louise)).isFalse();
            assertThat(auDossier.elements(redactrice(), monde.marc)).isEmpty();
        }

        @Test
        @DisplayName("un plan disparu et un partenaire inconnu se nomment encore, sans identifiant à l'écran")
        void disparus() {
            PlanDecrit fantome = new PlanDecrit(UUID.randomUUID(), monde.louise, "PSI", "Plan disparu", true);
            depot.nommer(new PartenaireAuPlan(UUID.randomUUID(), ICI, new PlanVise(fantome.plan(), monde.louise),
                    new PartenaireAuPlan.Engagement(UUID.randomUUID(), "Rôle", Optional.empty()),
                    new InscriptionAuPlan("inf.a", monde.maintenant()), Optional.empty()));
            depot.consigner(new ConsultationDuPlanPartage(UUID.randomUUID(), ICI, UUID.randomUUID(),
                    new PlanVise(fantome.plan(), monde.louise), "x", monde.maintenant(), 1));

            List<ElementDeChronologie> elements = auDossier.elements(redactrice(), monde.louise);
            assertThat(elements).extracting(element -> element.contenu().detail()).containsExactlyInAnyOrder(
                    "Partenaire nommé au plan : Partenaire retiré du répertoire — Rôle",
                    "Plan lu au portail par Partenaire (x), version 1");
            assertThat(elements).allSatisfy(element -> assertThat(element.contenu().titre())
                    .isEqualTo("Plan d'intervention — partenaires"));
        }
    }
}
