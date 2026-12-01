package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.Billetterie;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.NumeroDeReference;
import ca.vinaitsolution.telesoin.domain.billetterie.Ouverture;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SuiviDesBillets;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Ports de la billetterie du soutien (ADR-0105), réunis : l'établissement, le soutien et la supervision écrivent dans
 * la même billetterie, aux mêmes règles; l'horloge et les identifiants s'injectent ici.
 */
public record PortesDeLaBilletterie(Billetterie billetterie, SuiviDesBillets suivi, ReglesDuSoutien regles,
                                    Clock horloge, Supplier<UUID> identifiants) {

    Instant maintenant() {
        return horloge.instant();
    }

    Geste geste(String par) {
        return new Geste(identifiants.get(), par, maintenant());
    }

    /** Un numéro de l'année en cours au calendrier du soutien, et le geste d'ouverture. */
    Ouverture ouverture(String par) {
        Geste geste = geste(par);
        NumeroDeReference numero = billetterie.reserverUnNumero(geste.a().atZone(regles.calendrier().fuseau())
                .getYear());
        return new Ouverture(identifiants.get(), numero, geste);
    }

    BilletDeSoutien billet(UUID identifiant) {
        return billetterie.billet(identifiant).orElseThrow(() -> introuvable(identifiant));
    }

    static RessourceIntrouvable introuvable(UUID identifiant) {
        return new RessourceIntrouvable("refus.application.billetterie.aucune-demande-soutien",
                "Aucune demande de soutien « {{identifiant}} ».",
                ParametreDeRefus.texte("identifiant", String.valueOf(identifiant)));
    }

    /** Consigne le fait qu'un geste vient d'ajouter, et rend la vue de la demande. */
    VueDuBillet consigner(BilletDeSoutien billet, boolean pourLeSoutien) {
        billetterie.consigner(billet);
        return VueDuBillet.de(billet, regles, maintenant(), pourLeSoutien);
    }
}
