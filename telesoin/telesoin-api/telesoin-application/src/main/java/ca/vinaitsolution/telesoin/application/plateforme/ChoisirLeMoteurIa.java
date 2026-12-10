package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ChoixDeMoteurIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotAutorisationsIa;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotChoixDesMoteursIa;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurDIa;
import ca.vinaitsolution.telesoin.domain.plateforme.MoteurIaInvalide;
import ca.vinaitsolution.telesoin.domain.plateforme.TraceDeSaisie;
import java.time.Clock;
import java.time.LocalDate;

/**
 * Devis 20.3 (ADR-0027) — l'établissement retient, système par système, le moteur d'IA qui le sert,
 * parmi ceux que la plateforme offre.
 *
 * <p>L'établissement, non l'exploitation : le choix d'un moteur dit à qui ses données sont confiées, et
 * c'est l'organisme qui en répond (Contrat 10.26). La garde du fournisseur demeure : un modèle n'est
 * retenu que sous une autorisation écrite en vigueur à la date d'effet, inscrite au registre que tient
 * l'exploitation (ADR-0016); et aucun moteur traité hors du Canada n'est offert. Revenir aux règles
 * locales n'exige rien : moins d'IA est toujours permis (Devis 21.6).
 */
public class ChoisirLeMoteurIa {

    /** Permission du module « plateforme »; l'administration de l'établissement la reçoit à son modèle. */
    public static final String PERMISSION = "plateforme.gouvernance-ia.choisir-moteur";

    private final PerimetreDeLIa perimetre;
    private final DepotChoixDesMoteursIa depot;
    private final DepotAutorisationsIa autorisations;
    private final CalendrierDesEtablissements calendrier;

    public ChoisirLeMoteurIa(PerimetreDeLIa perimetre, DepotChoixDesMoteursIa depot,
                             DepotAutorisationsIa autorisations, CalendrierDesEtablissements calendrier) {
        this.perimetre = perimetre;
        this.depot = depot;
        this.autorisations = autorisations;
        this.calendrier = calendrier;
    }

    /**
     * @param moteur     clé d'un moteur offert pour le système
     * @param effectifDu facultatif : aujourd'hui, au calendrier de l'établissement, s'il est omis
     * @param motif      pourquoi ce moteur — une décision qui change le traitement des données se motive
     */
    public record DemandeDeChoix(String moteur, LocalDate effectifDu, String motif) {
    }

    @Journalise(ActeJournalise.CHOISIR_LE_MOTEUR_IA)
    public PerimetreDeLIa.VueChoixDeMoteurIa choisir(ContexteAutorisation contexte, String systeme,
                                                     DemandeDeChoix demande) {
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
        IdentifiantEtablissement etablissement = contexte.etablissement();
        MoteursDIa<?> moteurs = perimetre.moteursDu(systeme).orElseThrow(() -> new RessourceIntrouvable("refus.application.plateforme.aucun-systeme-ia-declare-plateforme",
                "Aucun système d'IA « {{systeme}} » n'est déclaré par la plateforme.",
                ParametreDeRefus.texte("systeme", String.valueOf(systeme))));
        if (!moteurs.offreUnChoix()) {
            throw new MoteurIaInvalide("refus.application.plateforme.plateforme-offre-moteur-rien-choisir",
                    "La plateforme n'offre qu'un moteur pour « {{systeme}} » : il n'y a rien à choisir.",
                    ParametreDeRefus.texte("systeme", String.valueOf(systeme)));
        }
        if (demande == null) {
            throw new MoteurIaInvalide("refus.application.plateforme.precisez-moteur-retenu-motif-choix",
                    "Précisez le moteur retenu et le motif du choix.");
        }
        MoteurDIa moteur = moteurs.offert(demande.moteur()).orElseThrow(() ->
                new MoteurIaInvalide("refus.application.plateforme.moteur-offert-choisissez-parmi-ceux-plateforme-declare",
                        "Ce moteur n'est pas offert pour « {{systeme}} » : choisissez parmi ceux que la plateforme "
                        + "déclare.",
                        ParametreDeRefus.texte("systeme", String.valueOf(systeme))));
        Clock horloge = calendrier.horlogeDe(etablissement);
        LocalDate aujourdHui = LocalDate.now(horloge);
        LocalDate effectifDu = demande.effectifDu() == null ? aujourdHui : demande.effectifDu();
        moteur.exigerUtilisableLe(autorisations.de(etablissement), effectifDu,
                "Le moteur « %s » ne peut pas être retenu".formatted(moteur.signature()));

        ChoixDeMoteurIa choix = new ChoixDeMoteurIa(systeme, moteur.cle(), effectifDu, demande.motif(),
                new TraceDeSaisie(contexte.identifiantUtilisateur(), horloge.instant()));
        depot.de(etablissement).choisir(choix, aujourdHui);
        depot.ajouter(etablissement, choix);
        return PerimetreDeLIa.VueChoixDeMoteurIa.de(choix);
    }
}
