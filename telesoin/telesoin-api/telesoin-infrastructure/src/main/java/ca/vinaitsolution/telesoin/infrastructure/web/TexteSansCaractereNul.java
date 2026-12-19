package ca.vinaitsolution.telesoin.infrastructure.web;

import tools.jackson.core.JsonParser;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.deser.jdk.StringDeserializer;
import tools.jackson.databind.module.SimpleModule;
import org.springframework.stereotype.Component;

/**
 * Refuse tout texte reçu en JSON qui contient le caractère nul (U+0000).
 *
 * <p>PostgreSQL ne sait pas le conserver dans un texte : la valeur échouait au pilote, au cœur d'une transaction, et
 * la requête finissait en 500 (balayage d'intrusion, charge de délimiteurs, TI-INJ-09, ADR-0145). Aucune saisie
 * légitime ne le contient; la lecture du corps le refuse donc, et le client reçoit un 400.
 */
@Component
public class TexteSansCaractereNul extends SimpleModule {

    public TexteSansCaractereNul() {
        super("TexteSansCaractereNul");
        addDeserializer(String.class, new Lecteur());
    }

    static final class Lecteur extends StringDeserializer {

        @Override
        public String deserialize(JsonParser lecteur, DeserializationContext contexte) {
            String texte = super.deserialize(lecteur, contexte);
            if (texte != null && texte.indexOf('\u0000') >= 0) {
                // Levée explicite : aucun gestionnaire de problèmes n'est déclaré, et un appel qui lève en cours de ligne
                // laisserait la ligne non mesurée par la couverture.
                throw contexte.weirdStringException(texte, String.class, "caractère nul refusé");
            }
            return texte;
        }
    }
}
