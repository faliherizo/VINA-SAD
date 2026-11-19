package ca.vinaitsolution.telesoin.application.bdd.soutien;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.soutien.AgirSousAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.MondeDuSoutien;
import ca.vinaitsolution.telesoin.application.soutien.VueAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Étapes de « Accès de soutien encadré — demande, décision et usage » (lot TI 12, CE-01 à CE-16), sur
 * le monde en mémoire du soutien.
 */
public class EtapesDeLAccesDeSoutien {

    private final MondeDuSoutien monde = new MondeDuSoutien();
    private UUID acces;
    private Object resultat;
    private RuntimeException refus;

    @Etantdonné("l'établissement {string} a fixé son plafond d'accès de soutien à {int} heures")
    public void plafond(String code, int heures) {
        monde.fixer(new IdentifiantEtablissement(code), "soutienDureeMaximaleHeures", String.valueOf(heures));
    }

    @Etantdonné("le soutien {string} a demandé {int} heures de {string} pour l'établissement {string}")
    public void aDemande(String qui, int heures, String portee, String code) {
        demande(qui, heures, portee, code);
        assertThat(refus).isNull();
    }

    @Quand("le soutien {string} demande {int} heures de {string} pour l'établissement {string}")
    public void demande(String qui, int heures, String portee, String code) {
        tenter(() -> {
            VueAccesDeSoutien vue = monde.demander.demander(MondeDuSoutien.soutien(qui), code,
                    new DemandeDeSoutien("Diagnostic d'un envoi", "BIL-2026-7", Set.of(PorteeDuSoutien.valueOf(portee)),
                            heures));
            acces = vue.identifiant();
            return vue;
        });
    }

    @Quand("l'administration de l'établissement demande un accès de soutien")
    public void administrationDemande() {
        tenter(() -> monde.demander.demander(MondeDuSoutien.administration("admin.b", MondeDuSoutien.ICI), "SQ-CN",
                new DemandeDeSoutien("Motif", "BIL-1", Set.of(PorteeDuSoutien.CONFIGURATION), 1)));
    }

    @Etantdonné("un accès de soutien en cours pour {string}, portée {string}, à l'établissement {string}")
    public void enCours(String qui, String portee, String code) {
        aDemande(qui, 4, portee, code);
        approuve("admin.b", code);
        assertThat(refus).isNull();
    }

    @Quand("l'administration {string} de l'établissement {string} approuve l'accès")
    public void approuve(String qui, String code) {
        tenter(() -> monde.decider.approuver(administration(qui, code), acces, null));
    }

    @Quand("une intervenante de l'établissement approuve l'accès")
    public void intervenanteApprouve() {
        tenter(() -> monde.decider.approuver(MondeDuSoutien.intervenante(), acces, null));
    }

    @Quand("l'administration {string} de l'établissement {string} révoque l'accès au motif {string}")
    public void revoque(String qui, String code, String motif) {
        tenter(() -> monde.decider.revoquer(administration(qui, code), acces, motif));
    }

    @Quand("{int} heures passent")
    public void passent(int heures) {
        monde.avancer(Duration.ofHours(heures));
    }

    @Quand("le soutien {string} lit la configuration de l'établissement {string}")
    public void litLaConfiguration(String qui, String code) {
        tenter(() -> monde.agir.configuration(MondeDuSoutien.soutien(qui), code, acces));
    }

    @Etantdonné("le soutien {string} a lu deux fois la configuration de l'établissement {string}")
    public void aLuDeuxFois(String qui, String code) {
        litLaConfiguration(qui, code);
        litLaConfiguration(qui, code);
        assertThat(refus).isNull();
    }

    @Etantdonné("une consultation de dossier inscrite au journal de l'établissement {string}")
    public void consultationAuJournal(String code) {
        monde.journaliser(new IdentifiantEtablissement(code), Duration.ofHours(1));
    }

    @Quand("le soutien {string} lit le journal de l'établissement {string}")
    public void litLeJournal(String qui, String code) {
        tenter(() -> monde.agir.journal(MondeDuSoutien.soutien(qui), code, acces, null, null, Pagination.premiere()));
    }

    @Quand("l'administration {string} de l'établissement {string} consulte les actes de l'accès")
    public void consulteLesActes(String qui, String code) {
        tenter(() -> monde.decider.actes(administration(qui, code), acces));
    }

    @Quand("l'administration {string} de l'établissement {string} consulte les accès en cours")
    public void consulteEnCours(String qui, String code) {
        tenter(() -> monde.decider.enCours(administration(qui, code)));
    }

    @Quand("le soutien liste ses accès")
    public void listeSesAcces() {
        tenter(() -> monde.demander.lister(MondeDuSoutien.soutien("soutien.a")));
    }

    @Alors("l'accès demandé est « En attente » pour l'établissement {string}")
    public void enAttente(String code) {
        VueAccesDeSoutien vue = (VueAccesDeSoutien) resultat;
        assertThat(vue.situationEnClair()).isEqualTo("En attente");
        assertThat(vue.etablissement()).isEqualTo(code);
        assertThat(monde.acces).containsKey(vue.identifiant());
    }

    @Alors("l'accès demandé est « En cours » avec une échéance au fuseau {string}")
    public void enCoursAvecEcheance(String fuseau) {
        VueAccesDeSoutien vue = (VueAccesDeSoutien) resultat;
        assertThat(vue.situationEnClair()).isEqualTo("En cours");
        assertThat(vue.fuseau()).isEqualTo(fuseau);
        assertThat(vue.echeanceLocale()).isNotNull();
    }

    @Alors("la demande est refusée faute de droit")
    public void fauteDeDroit() {
        assertThat(refus).isInstanceOf(AccesRefuse.class);
    }

    @Alors("la demande est introuvable pour le soutien")
    public void introuvable() {
        assertThat(refus).isInstanceOf(RessourceIntrouvable.class);
    }

    @Alors("la demande est refusée par la règle « plafond »")
    public void parLePlafond() {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("plafond");
    }

    @Alors("les paramètres de la plateforme sont rendus")
    @SuppressWarnings("unchecked")
    public void parametresRendus() {
        assertThat(refus).isNull();
        assertThat((List<AgirSousAccesDeSoutien.VueParametres>) resultat)
                .extracting(AgirSousAccesDeSoutien.VueParametres::module).containsExactly("plateforme");
    }

    @Alors("{int} acte(s) du soutien est/sont rattaché(s) à l'accès")
    public void actesRattaches(int nombre) {
        assertThat(monde.actes).hasSize(nombre).allMatch(acte -> acte.acces().equals(acces));
    }

    @Alors("le journal lu compte {int} entrée sans usager")
    @SuppressWarnings("unchecked")
    public void journalLu(int nombre) {
        assertThat(refus).isNull();
        assertThat(((Page<AgirSousAccesDeSoutien.VueEntree>) resultat).elements()).hasSize(nombre)
                .allMatch(entree -> entree.acte().equals("CONSULTER_DOSSIER"));
        assertThat(AgirSousAccesDeSoutien.VueEntree.class.getRecordComponents())
                .noneMatch(composant -> composant.getName().contains("usager"));
    }

    @Alors("elle voit {int} actes de portée {string}")
    @SuppressWarnings("unchecked")
    public void voitLesActes(int nombre, String portee) {
        assertThat((List<VueAccesDeSoutien.VueActe>) resultat).hasSize(nombre)
                .allMatch(acte -> acte.portee().equals(portee));
    }

    @Alors("elle voit {int} accès en cours, avec son échéance")
    @SuppressWarnings("unchecked")
    public void voitEnCours(int nombre) {
        assertThat((List<VueAccesDeSoutien>) resultat).hasSize(nombre)
                .allMatch(vue -> vue.situation().equals("EN_COURS") && vue.echeanceLocale() != null);
    }

    @Alors("il voit {int} accès « En attente »")
    @SuppressWarnings("unchecked")
    public void voitEnAttente(int nombre) {
        assertThat((List<VueAccesDeSoutien>) resultat).hasSize(nombre)
                .allMatch(vue -> vue.situationEnClair().equals("En attente"));
    }

    private static ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation administration(String qui,
                                                                                               String code) {
        return MondeDuSoutien.administration(qui, new IdentifiantEtablissement(code));
    }

    private void tenter(Supplier<Object> geste) {
        refus = null;
        resultat = null;
        try {
            resultat = geste.get();
        } catch (AccesRefuse | RessourceIntrouvable | RegleMetierViolee echec) {
            refus = echec;
        }
    }
}
