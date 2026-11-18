package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;

/**
 * Le dossier de santé d'un usager, vu par l'équipe : ses quatre volets en une réponse.
 *
 * <p>Cinq volets s'affichent ensemble : quatre requêtes produiraient quatre états de chargement
 * décalés, et l'écran clignoterait. Le dossier d'un usager tient largement dans une réponse.
 *
 * <p><strong>Porte du soin</strong> (DYN-09). Chaque volet se lit sous le titre d'accès au dossier,
 * qui admet aussi l'usager lui-même et le proche consenti — ils lisent la même matière dans « Ma
 * santé ». Cette vue-ci est celle de l'équipe : elle exige la consultation du dossier, ce que faisait
 * jusqu'ici la porte du transport par rôle codé. Décidée ici, elle s'ouvre à un rôle personnalisé
 * qui porte la permission; la portée d'équipe s'applique ensuite, volet par volet (FONC-T01).
 */
public class ConsulterLeDossierDeSante {

    private final TenirLaListeDesProblemes problemes;
    private final TenirLesAllergies allergies;
    private final TenirLeProfilMedicamenteux medication;
    private final TenirLesConsultations consultations;

    public ConsulterLeDossierDeSante(TenirLaListeDesProblemes problemes, TenirLesAllergies allergies,
                                     TenirLeProfilMedicamenteux medication, TenirLesConsultations consultations) {
        this.problemes = problemes;
        this.allergies = allergies;
        this.medication = medication;
        this.consultations = consultations;
    }

    /** Les quatre volets du dossier. */
    public record VueDossier(List<VuesDuDossierDeSante.VueProbleme> problemes,
                             TenirLesAllergies.VoletAllergique allergies,
                             List<VuesDuDossierDeSante.VueMedication> medication,
                             List<VuesDuDossierDeSante.VueConsultation> consultations) {
    }

    public VueDossier executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("dossier-sante.dossier.consulter", Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        return new VueDossier(
                problemes.consulter(contexte, usager),
                allergies.consulter(contexte, usager),
                medication.consulter(contexte, usager),
                consultations.consulter(contexte, usager));
    }
}
