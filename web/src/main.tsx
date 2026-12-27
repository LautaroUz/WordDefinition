import { render } from "preact";
import { languages, pickLanguage } from "./strings";
import "./style.css";

const language = pickLanguage(navigator.languages);
const strings = languages[language];
document.documentElement.lang = language;

render(
  <main>
    <h1>{strings.title}</h1>
    <p>{strings.comingSoon}</p>
  </main>,
  document.getElementById("app")!,
);
