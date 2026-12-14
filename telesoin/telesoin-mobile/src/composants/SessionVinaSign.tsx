import { StyleSheet, useWindowDimensions } from 'react-native';
import { WebView } from 'react-native-webview';

import { AvisVinaSign, SessionSurPlace, avisDuMessage, hauteurDeLaSession, navigationAdmise }
  from '../intervenant/signature-sur-place';
import { theme } from '../theme';

/**
 * La session de VinaSign dans une vue web native (ADR-0262) : restreinte à l'origine de VinaSign — aucune autre
 * navigation, aucune fenêtre, aucun fichier —, sans témoin gardé (navigation privée). Les avis arrivent par le pont
 * de la vue (`window.ReactNativeWebView.postMessage`), au même format que dans l'iframe du web; aucun n'est cru sur
 * parole : la confirmation relit l'enveloppe chez VinaSign.
 */
export function SessionVinaSign({ session, titre, surAvis }: {
  readonly session: SessionSurPlace;
  readonly titre: string;
  readonly surAvis: (avis: AvisVinaSign) => void;
}) {
  const fenetre = useWindowDimensions();
  return (
    <WebView
      style={[styles.vue, { height: hauteurDeLaSession(fenetre.height) }]}
      source={{ uri: session.adresse }}
      originWhitelist={[session.origine]}
      onShouldStartLoadWithRequest={(requete) => navigationAdmise(requete.url, session.origine)}
      onMessage={(evenement) => {
        const avis = avisDuMessage(evenement.nativeEvent.data);
        if (avis) {
          surAvis(avis);
        }
      }}
      onError={() => surAvis('error')}
      incognito
      setSupportMultipleWindows={false}
      javaScriptCanOpenWindowsAutomatically={false}
      allowFileAccess={false}
      allowsBackForwardNavigationGestures={false}
      accessibilityLabel={titre}
      testID="session-vinasign"
    />
  );
}

const styles = StyleSheet.create({
  vue: { width: '100%', borderWidth: 2, borderColor: theme.bordureControle, borderRadius: theme.rayon },
});
