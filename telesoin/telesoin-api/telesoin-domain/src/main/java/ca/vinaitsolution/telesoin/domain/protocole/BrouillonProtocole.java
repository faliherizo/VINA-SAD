package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Protocole en cours de rédaction par un pilote clinique.
 *
 * <p>Décision d'architecture AD-15. Le régime versionné (AD-03) interdit de modifier une version en
 * vigueur — mais un pilote construit un protocole par essais successifs. Lui imposer une version par
 * frappe de clavier produirait des centaines de versions illisibles. D'où deux états distincts : le
 * brouillon, librement modifiable et jamais utilisé par un suivi ; et la version publiée, immuable et
 * seule utilisable.
 *
 * <p>La validation a lieu <strong>à l'enregistrement</strong>, pas à la publication : un pilote qui
 * saisit une tolérance absurde doit l'apprendre tout de suite, pas trois écrans plus loin.
 */
public final class BrouillonProtocole {

    private final String code;
    private final IdentifiantEtablissement etablissement;

    private String libelle;
    private final List<ParametreSuivi> parametres = new ArrayList<>();
    private final List<RegleAlerte> regles = new ArrayList<>();
    private final List<String> questionnaires = new ArrayList<>();
    private String modifiePar;
    private Instant modifieA;

    private BrouillonProtocole(String code, IdentifiantEtablissement etablissement, String libelle) {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.code-protocole-obligatoire",
                    "Le code du protocole est obligatoire.");
        }
        if (!code.matches("^[A-Z0-9][A-Z0-9-]{1,63}$")) {
            throw new RegleMetierViolee("refus.domaine.protocole.code-protocole-doit-etre-majuscules-chiffres-tirets",
                    "Le code du protocole doit être en majuscules, chiffres ou tirets — « {{code}} » ne convient pas.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        this.code = code;
        this.etablissement = Objects.requireNonNull(etablissement);
        renommer(libelle);
    }

    public static BrouillonProtocole creer(String code, IdentifiantEtablissement etablissement,
                                           String libelle, String auteur, Instant maintenant) {
        BrouillonProtocole brouillon = new BrouillonProtocole(code, etablissement, libelle);
        brouillon.marquerModifie(auteur, maintenant);
        return brouillon;
    }

    /** Reconstitution depuis la persistance — réservée aux adaptateurs. */
    public static BrouillonProtocole reconstituer(String code, IdentifiantEtablissement etablissement,
                                                  String libelle, List<ParametreSuivi> parametres,
                                                  List<RegleAlerte> regles, List<String> questionnaires,
                                                  String modifiePar, Instant modifieA) {
        BrouillonProtocole brouillon = new BrouillonProtocole(code, etablissement, libelle);
        brouillon.parametres.addAll(parametres == null ? List.of() : parametres);
        brouillon.regles.addAll(regles == null ? List.of() : regles);
        brouillon.questionnaires.addAll(questionnaires == null ? List.of() : questionnaires);
        brouillon.modifiePar = modifiePar;
        brouillon.modifieA = modifieA;
        return brouillon;
    }

    public void renommer(String nouveauLibelle) {
        if (nouveauLibelle == null || nouveauLibelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.libelle-protocole-obligatoire",
                    "Le libellé du protocole est obligatoire.");
        }
        this.libelle = nouveauLibelle.trim();
    }

    /** Remplace la liste des paramètres suivis. Un paramètre ne peut y figurer deux fois. */
    public void definirLesParametres(List<ParametreSuivi> nouveaux, String auteur, Instant maintenant) {
        List<ParametreSuivi> retenus = nouveaux == null ? List.of() : nouveaux;
        long distincts = retenus.stream().map(ParametreSuivi::parametre).distinct().count();
        if (distincts != retenus.size()) {
            throw new RegleMetierViolee("refus.domaine.protocole.meme-parametre-peut-etre-suivi-fois-protocole",
                    "Un même paramètre ne peut être suivi qu'une fois par protocole.");
        }
        parametres.clear();
        parametres.addAll(retenus);
        marquerModifie(auteur, maintenant);
    }

    /**
     * Remplace les règles d'alerte. Chaque règle doit porter sur un paramètre effectivement suivi :
     * une règle sur un paramètre non collecté ne se déclencherait jamais, et son absence de
     * déclenchement passerait pour une absence de problème.
     */
    public void definirLesRegles(List<RegleAlerte> nouvelles, String auteur, Instant maintenant) {
        List<RegleAlerte> retenues = nouvelles == null ? List.of() : nouvelles;

        long codesDistincts = retenues.stream().map(RegleAlerte::code).distinct().count();
        if (codesDistincts != retenues.size()) {
            throw new RegleMetierViolee("refus.domaine.protocole.deux-regles-peuvent-partager-meme-code",
                    "Deux règles ne peuvent pas partager le même code.");
        }

        List<Parametre> suivis = parametres.stream().map(ParametreSuivi::parametre).toList();
        for (RegleAlerte regle : retenues) {
            if (!suivis.contains(regle.parametre())) {
                throw new RegleMetierViolee("refus.domaine.protocole.regle-porte-qui-suivi-protocole",
                        "La règle « {{regle}} » porte sur {{regle2}}, qui n'est pas suivi par ce protocole.",
                        ParametreDeRefus.texte("regle", String.valueOf(regle.code())),
                        ParametreDeRefus.texte("regle2", String.valueOf(regle.parametre().libelle())));
            }
        }
        // Une règle qui observe un questionnaire que le protocole ne présente pas ne se
        // déclencherait jamais : l'usager ne répond pas à ce qu'on ne lui demande pas. Le pilote
        // croirait avoir armé une surveillance qui n'existe pas.
        for (RegleAlerte regle : retenues) {
            if (regle instanceof RegleAlerte.ReponseAuQuestionnaire surReponse
                    && !questionnaires.contains(surReponse.codeQuestionnaire())) {
                throw new RegleMetierViolee("refus.domaine.protocole.regle-observe-questionnaire-protocole-presente-declencherait-jamais",
                        "La règle « {{regle}} » observe le questionnaire {{surReponse}}, que ce protocole ne présente pas : elle ne se déclencherait jamais.",
                        ParametreDeRefus.texte("regle", String.valueOf(regle.code())),
                        ParametreDeRefus.texte("surReponse", String.valueOf(surReponse.codeQuestionnaire())));
            }
        }

        regles.clear();
        regles.addAll(retenues);
        marquerModifie(auteur, maintenant);
    }

    public void rattacherUnQuestionnaire(String codeQuestionnaire, String auteur, Instant maintenant) {
        if (codeQuestionnaire == null || codeQuestionnaire.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.code-questionnaire-obligatoire",
                    "Le code du questionnaire est obligatoire.");
        }
        if (!questionnaires.contains(codeQuestionnaire)) {
            questionnaires.add(codeQuestionnaire);
        }
        marquerModifie(auteur, maintenant);
    }

    /**
     * Vérifie qu'un brouillon est publiable. Un protocole sans paramètre n'attend rien et ne
     * produirait aucune occurrence : il donnerait un suivi silencieux, ce qui est pire qu'aucun suivi.
     */
    public void exigerPubliable() {
        if (parametres.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.protocole.protocole-publiable-doit-suivre-moins-parametre",
                    "Un protocole publiable doit suivre au moins un paramètre.");
        }
    }

    private void marquerModifie(String auteur, Instant maintenant) {
        if (auteur == null || auteur.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.protocole.auteur-modification-doit-etre-identifie",
                    "L'auteur de la modification doit être identifié.");
        }
        this.modifiePar = auteur;
        this.modifieA = maintenant;
    }

    public String code() {
        return code;
    }

    public IdentifiantEtablissement etablissement() {
        return etablissement;
    }

    public String libelle() {
        return libelle;
    }

    public List<ParametreSuivi> parametres() {
        return Collections.unmodifiableList(parametres);
    }

    public List<RegleAlerte> regles() {
        return Collections.unmodifiableList(regles);
    }

    public List<String> questionnaires() {
        return Collections.unmodifiableList(questionnaires);
    }

    public String modifiePar() {
        return modifiePar;
    }

    public Instant modifieA() {
        return modifieA;
    }
}
