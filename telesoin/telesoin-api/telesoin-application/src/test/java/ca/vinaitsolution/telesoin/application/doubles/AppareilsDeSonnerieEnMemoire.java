package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.communication.sonnerie.AppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.DepotAppareilsDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.IssueDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.JetonDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.PasserelleDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.SignalDeSonnerie;
import ca.vinaitsolution.telesoin.domain.communication.sonnerie.VoieDeSonnerie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/** Les appareils de sonnerie en mémoire, et une passerelle qui consigne ce qu'on lui pousse (US-634). */
public final class AppareilsDeSonnerieEnMemoire implements DepotAppareilsDeSonnerie {

    /** Clé : établissement et jeton — le même jeton dans l'établissement remplace l'inscription. */
    public final Map<String, AppareilDeSonnerie> contenu = new LinkedHashMap<>();

    private static String cle(IdentifiantEtablissement etablissement, String jeton) {
        return etablissement.code() + "|" + jeton;
    }

    @Override
    public void enregistrer(AppareilDeSonnerie appareil) {
        contenu.put(cle(appareil.etablissement(), appareil.jeton().valeur()), appareil);
    }

    @Override
    public List<AppareilDeSonnerie> duDossier(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return contenu.values().stream().filter(appareil -> appareil.etablissement().equals(etablissement))
                .filter(appareil -> appareil.usager().equals(usager)).toList();
    }

    @Override
    public void retirer(IdentifiantEtablissement etablissement, JetonDeSonnerie jeton) {
        contenu.remove(cle(etablissement, jeton.valeur()));
    }

    @Override
    public void retirerDe(IdentifiantEtablissement etablissement, String utilisateur, String jeton) {
        AppareilDeSonnerie appareil = contenu.get(cle(etablissement, jeton));
        if (appareil != null && appareil.utilisateur().equals(utilisateur)) {
            contenu.remove(cle(etablissement, jeton));
        }
    }

    /** Une passerelle d'essai : consigne chaque poussée et répond selon la règle donnée. */
    public static final class PasserelleEnregistreuse implements PasserelleDeSonnerie {

        public record Poussee(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
        }

        public final List<Poussee> poussees = new ArrayList<>();
        private final VoieDeSonnerie voie;
        private final Function<JetonDeSonnerie, IssueDeSonnerie> reponse;

        public PasserelleEnregistreuse(VoieDeSonnerie voie, Function<JetonDeSonnerie, IssueDeSonnerie> reponse) {
            this.voie = voie;
            this.reponse = reponse;
        }

        public PasserelleEnregistreuse(VoieDeSonnerie voie) {
            this(voie, jeton -> new IssueDeSonnerie.Remise());
        }

        @Override
        public VoieDeSonnerie voie() {
            return voie;
        }

        @Override
        public IssueDeSonnerie pousser(JetonDeSonnerie jeton, SignalDeSonnerie signal) {
            poussees.add(new Poussee(jeton, signal));
            return reponse.apply(jeton);
        }
    }
}
