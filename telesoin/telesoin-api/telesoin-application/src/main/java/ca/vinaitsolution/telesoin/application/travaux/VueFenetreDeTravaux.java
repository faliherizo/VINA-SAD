package ca.vinaitsolution.telesoin.application.travaux;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.travaux.AnnonceDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.AvisDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.EtatDeLaFenetre;
import ca.vinaitsolution.telesoin.domain.travaux.FenetreDeTravaux;
import ca.vinaitsolution.telesoin.domain.travaux.IssueDeLAvis;
import ca.vinaitsolution.telesoin.domain.travaux.NatureDeLAvis;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Une fenêtre de travaux telle que l'exploitation la voit (ADR-0187), avec le décompte des avis envoyés.
 *
 * @param motifEnAnglais {@code null} s'il n'est pas rédigé
 * @param annuleePar     {@code null} pour une fenêtre planifiée
 * @param annuleeA       {@code null} pour une fenêtre planifiée
 */
public record VueFenetreDeTravaux(UUID identifiant, EnvironnementDesTravaux environnement, Instant debut, Instant fin,
                                  long dureeEnMinutes, boolean touteLaPlateforme, List<String> etablissements,
                                  String motif, String motifEnAnglais, boolean urgente, boolean exclueDuCalcul,
                                  EtatDeLaFenetre etat, String annonceePar, Instant annonceeA, String annuleePar,
                                  Instant annuleeA, VueDesAvis avis) {

    public VueFenetreDeTravaux {
        etablissements = List.copyOf(etablissements);
    }

    /** Le décompte des avis de l'annonce; les établissements touchés qui n'avaient aucun contact. */
    public record VueDesAvis(long remis, long nonRemis, long sansRelais, List<String> etablissementsSansContact) {

        public VueDesAvis {
            etablissementsSansContact = List.copyOf(etablissementsSansContact);
        }

        static VueDesAvis de(List<AvisDeTravaux> avis) {
            return new VueDesAvis(compter(avis, IssueDeLAvis.REMIS), compter(avis, IssueDeLAvis.NON_REMIS),
                    compter(avis, IssueDeLAvis.SANS_RELAIS), avis.stream()
                    .filter(un -> un.envoi().issue() == IssueDeLAvis.SANS_CONTACT)
                    .map(un -> un.etablissement().code()).distinct().sorted().toList());
        }

        private static long compter(List<AvisDeTravaux> avis, IssueDeLAvis issue) {
            return avis.stream().filter(un -> un.envoi().issue() == issue).count();
        }
    }

    static VueFenetreDeTravaux de(FenetreDeTravaux fenetre, List<AvisDeTravaux> avis) {
        AnnonceDeTravaux annonce = fenetre.annonce();
        List<AvisDeTravaux> annonces = avis.stream()
                .filter(un -> un.nature() == NatureDeLAvis.ANNONCE).toList();
        return new VueFenetreDeTravaux(fenetre.identifiant(), annonce.environnement(), annonce.plage().debut(),
                annonce.plage().fin(), annonce.plage().dureeEnMinutes(), annonce.portee().touteLaPlateforme(),
                annonce.portee().etablissements().stream().map(IdentifiantEtablissement::code).sorted().toList(),
                annonce.motif().enFrancais(), annonce.motif().enAnglais(), annonce.regime().urgente(),
                annonce.regime().exclueDuCalcul(), fenetre.etat(), fenetre.annoncee().par(), fenetre.annoncee().a(),
                fenetre.annulee().map(FenetreDeTravaux.Signature::par).orElse(null),
                fenetre.annulee().map(FenetreDeTravaux.Signature::a).orElse(null), VueDesAvis.de(annonces));
    }
}
