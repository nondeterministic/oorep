package org.multics.baueran.frep.shared.sec_frontend

import org.scalajs.dom
import org.multics.baueran.frep.shared.frontend.{CaseSection, MainView, OorepHtmlButton, OorepHtmlElement}
import org.multics.baueran.frep.shared.Defs.{CookieFields, HeaderFields}
import org.multics.baueran.frep.shared.{Caze, HttpRequest2}
import scalatags.JsDom.all.*
import org.scalajs.dom.{Event, html}
import io.circe.syntax.*
import io.circe.*
import io.circe.generic.semiauto.{deriveDecoder, deriveEncoder}
import io.circe.parser.*
import io.circe.syntax.*
import org.multics.baueran.frep.shared.TopLevelUtilCode.getDocumentCsrfCookie

object AddToFileModal extends FileModal("AddToFileModal__") with OorepHtmlElement {
  def getId() = "addToFileModal"

  object CloseButton extends OorepHtmlButton {
    def getId() = "AddToFileModal_CloseButton_fsdfsd2345rsfd"

    def apply() = {
      button(id:=getId(), `type` := "button", cls := "close", data.dismiss := "modal", "\u00d7")
    }
  }

  object SubmitButton extends OorepHtmlButton {
    def getId() = "submitAddToFileModal"

    def apply() = {
      button(cls := "btn btn-primary mb-2", style := "margin-left:8px;", `type` := "button", id := getId(), disabled := true,
        "Submit",
        onclick := { (event: Event) =>
          CaseSection.descr match {
            case Some(caze) =>
              HttpRequest2("sec/save_case")
                .withHeaders((HeaderFields.csrfToken.toString(), getDocumentCsrfCookie().getOrElse("")))
                .onSuccess((response: String) => {
                  parse(response) match {
                    case Right(jsonCase) => {
                      val cursor = jsonCase.hcursor
                      cursor.as[Caze] match {
                        case Right(caze) => {
                          CaseSection.descr = Some(caze)
                          CaseSection.cRubrics = caze.rubrics.toSet
                          CaseSection.updateCurrOpenFile(selected_file_id)
                          MainView.toggleOnBeforeUnload()

                          // TODO: Not sure if, after the above, we still need this costly call to updateCaseViewAndDatastructures()
                          CaseSection.updateCaseViewAndDataStructures()
                          CaseSection.updateCaseHeaderView()
                          AddToFileModal.CloseButton.click()
                        }
                        case Left(err) => println("AddToFileModal: Decoding of case failed: " + err)
                      }
                    }
                    case Left(err) => println("AddToFileModal: Parsing of case (is it JSON?): " + err)
                  }
                })
                .onFailure((msg: String) => {
                  if (org.multics.baueran.frep.shared.frontend.Notify.noAlertsVisible())
                    new org.multics.baueran.frep.shared.frontend.Notify("tempFeedbackAlert", if (msg != null && msg.nonEmpty) msg else "Saving case failed.")
                })
                .post(
                  "fileId" -> selected_file_id.getOrElse(-1).toString(),
                  "case" -> caze.asJson.toString()
                )
            case None =>
              println("ERROR: AddToFileModal: no case description available to complete operation. This should never have happened.")
          }
        }
      )
    }
  }

  def apply() = {
    div(cls:="modal fade", tabindex:="-1", role:="dialog", id:=getId(),
      onshow := { (event: Event) =>
        if (selected_file_id == None)
          SubmitButton.disable()
      },
      div(cls:="modal-dialog modal-dialog-centered", role:="document", style:="min-width: 80%;",
        div(cls:="modal-content",
          div(cls:="modal-header",
            h5(cls:="modal-title", "Choose file to add current case to"),
            CloseButton()
          ),
          div(cls:="modal-body",
            modalBodyFileSelection(),
            div(cls:="form-group d-flex flex-row-reverse",
              SubmitButton(),
              button(data.dismiss:="modal", cls:="btn mb-2 btn-secondary",
                onclick := { (event: Event) =>
                  unselectAll()
                },
                "Cancel")
            )
          )
        )
      )
    )
  }

}
