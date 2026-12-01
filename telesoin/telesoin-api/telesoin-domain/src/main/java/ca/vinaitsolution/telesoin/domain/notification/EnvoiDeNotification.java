package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;

/**
 * Une notification dans la boîte d'envoi (ADR-0095) : déposée dans la transaction qui la fait naître, puis livrée
 * par le relais, repris à délai croissant tant que l'échec est temporaire. Une fois livrée ou abandonnée, elle ne
 * change plus.
 */
public record EnvoiDeNotification(NotificationPoussee notification, Etat etat, int tentatives,
                                  Instant prochaineTentative) {

    public enum Etat {
        EN_ATTENTE, LIVREE, ABANDONNEE
    }

    /**
     * Ce que produit une tentative : l'envoi après elle, la ligne du journal, et les reçus que la passerelle laisse
     * à relire quand elle l'a acceptée (ADR-0109).
     */
    public record Consignation(EnvoiDeNotification envoi, TentativeDeLivraison tentative, List<RecuARelire> recus) {

        public Consignation {
            recus = recus == null ? List.of() : List.copyOf(recus);
        }
    }

    public EnvoiDeNotification {
        if (notification == null || etat == null || prochaineTentative == null || tentatives < 0) {
            throw new RegleMetierViolee("refus.domaine.notification.envoi-porte-notification-etat-prochaine-tentative",
                    "Un envoi porte sa notification, son état et sa prochaine tentative.");
        }
    }

    /** Un envoi neuf, à tenter dès que le relais passe. */
    public static EnvoiDeNotification deposer(NotificationPoussee notification) {
        return new EnvoiDeNotification(notification, Etat.EN_ATTENTE, 0, notification.creeeLe());
    }

    public boolean estDu(Instant maintenant) {
        return etat == Etat.EN_ATTENTE && !prochaineTentative.isAfter(maintenant);
    }

    /** L'issue d'une tentative : livrée, reprise plus tard, ou abandonnée — échec définitif ou tentatives épuisées. */
    public Consignation consigner(ResultatDeLivraison resultat, Instant maintenant, PolitiqueDeReprise reprise) {
        if (etat != Etat.EN_ATTENTE) {
            throw new RegleMetierViolee("refus.domaine.notification.envoi-livre-abandonne-tente-plus",
                    "Un envoi livré ou abandonné ne se tente plus.");
        }
        int numero = tentatives + 1;
        TentativeDeLivraison tentative = new TentativeDeLivraison(notification.identifiant(), numero, maintenant,
                TentativeDeLivraison.issueDe(resultat), resultat.detail());
        List<RecuARelire> recus = resultat instanceof ResultatDeLivraison.Livree livree ? livree.recus().stream()
                .map(recu -> new RecuARelire(notification.identifiant(), notification.etablissement(), recu,
                        maintenant)).toList() : List.of();
        return new Consignation(apres(resultat, numero, maintenant, reprise), tentative, recus);
    }

    private EnvoiDeNotification apres(ResultatDeLivraison resultat, int numero, Instant maintenant,
                                      PolitiqueDeReprise reprise) {
        if (resultat instanceof ResultatDeLivraison.Livree) {
            return new EnvoiDeNotification(notification, Etat.LIVREE, numero, maintenant);
        }
        if (resultat instanceof ResultatDeLivraison.EchecDefinitif || reprise.estEpuisee(numero)) {
            return new EnvoiDeNotification(notification, Etat.ABANDONNEE, numero, maintenant);
        }
        return new EnvoiDeNotification(notification, Etat.EN_ATTENTE, numero,
                maintenant.plus(reprise.delaiApres(numero)));
    }
}
