package org.multics.baueran.frep.shared.sec_frontend

import org.multics.baueran.frep.shared.{HttpRequest2, Member, MyDate}
import org.multics.baueran.frep.shared.frontend.{OorepHtmlButton, OorepHtmlElement, OorepHtmlInput}
import scalatags.JsDom.all.*
import org.scalajs.dom
import org.scalajs.dom.Event
import io.circe.parser.parse

object SettingsModal extends OorepHtmlElement {
  def getId() = "SettingsModal_UniqueId_783424hjkshdfuih324793284"

  private var currentMember: Option[Member] = None

  def updateWithDataFromDB(memberId: Int) = {
    HttpRequest2("sec/settings")
      .withQueryParameters("memberId" -> memberId.toString)
      .onSuccess((response: String) =>
        parse(response) match {
          case Right(jsonMember) => {
            val cursor = jsonMember.hcursor
            cursor.as[Member] match {
              case Right(member) => {
                currentMember = Some(member)
              }
              case Left(error) => {
                println(s"SettingsModal: Received corrupted member data from backend: ${error}")
              }
            }
          }
          case Left(error) => {
            println(s"SettingsModal: Received corrupted JSON data from backend: ${error}")
          }
        }
      )
      .send()
  }

  private object CloseButton extends OorepHtmlButton {
    def getId() = "SettingsModal_CloseButton_982347dfg"
    def apply() = {
      button(id := getId(), `type` := "button", cls := "close", data.dismiss := "modal", "\u00d7")
    }
  }

  private object Form extends OorepHtmlElement {
    def getId() = "SettingsModal_Form_892347932847923"

    class ReadOnlyField(fieldId: String, placeholderText: String = "") extends OorepHtmlInput {
      def getId() = fieldId
      def apply() = {
        input(cls := "form-control",
          id := getId(),
          placeholder := placeholderText,
          readonly := true
        )
      }
    }

    object TitleInput extends ReadOnlyField("SettingsModal_Form_TitleInput_2384972a", "Title")
    object RealNameInput extends ReadOnlyField("SettingsModal_Form_RealNameInput_2384972b", "Real name")
    object UsernameInput extends ReadOnlyField("SettingsModal_Form_UsernameInput_9823749", "Username")
    object EmailInput extends ReadOnlyField("SettingsModal_Form_EmailInput_2384972", "Email address")
    object MobileInput extends ReadOnlyField("SettingsModal_Form_MobileInput_2384972c", "Mobile")
    object CountryInput extends ReadOnlyField("SettingsModal_Form_CountryInput_2384972d", "Country")
    object CompanyInput extends ReadOnlyField("SettingsModal_Form_CompanyInput_2384972e", "Company")
    object ProfessionInput extends ReadOnlyField("SettingsModal_Form_ProfessionInput_2384972f", "Profession")
    object StudentUntilInput extends ReadOnlyField("SettingsModal_Form_StudentUntilInput_2384972g", "Student until")
    object LastSeenInput extends ReadOnlyField("SettingsModal_Form_LastSeenInput_2384972h", "Last seen")

    object SubmitButton extends OorepHtmlButton {
      def getId() = "SettingsModal_Form_SubmitButton_23847923"

      def onSubmit = (event: Event) => {
        event.preventDefault()
        // TODO: Save settings
        //
        //          HttpRequest2("sec/save_settings")
        //            .withHeaders((HeaderFields.csrfToken.toString(), getDocumentCsrfCookie().getOrElse("")))
        //            .onSuccess((_) => {
        //              CaseSection.updateCaseViewAndDataStructures()
        //              SettingsModal.CloseButton.click()
        //            })
        //            .onFailure((_) => {
        //              if (Notify.noAlertsVisible())
        //                new Notify("tempFeedbackAlert", "Saving settings failed. Server error.")
        //            })
        //            .post(
        //              "username" -> username,
        //              "email" -> email
        //            )
      }

      def apply() = {
        button(cls := "btn btn-primary mb-2", style := "margin-left:8px;", `type` := "submit", id := getId(), disabled := true,
          onclick := onSubmit,
          "Submit")
      }
    }

    object CancelButton extends OorepHtmlButton {
      def getId() = "SettingsModal_Form_CancelButton_23849723"
      def apply() = {
        button(cls := "btn mb-2 btn-secondary", data.dismiss := "modal",
          "Cancel",
          onclick := { (event: Event) =>
            event.preventDefault()
          })
      }
    }

    private def validateInputs(): Unit = {
      // TODO: For now, the settings dialog cannot be edited, only cancelled.
      //  To allow editing, uncomment the following and enable the write method to transmit changes back to the backend.
      //
      //      if (UsernameInput.getText().trim.length > 0 && EmailInput.getText().trim.length > 0)
      //        SubmitButton.enable()
      //      else
      //        SubmitButton.disable()
    }

    private def fieldRow(labelText: String, field: ReadOnlyField) =
      div(cls := "form-group row align-items-center",
        label(`for` := field.getId(), cls := "col-sm-3 col-form-label", labelText),
        div(cls := "col-sm-9",
          field()
        )
      )

    def setFromMember(member: Member): Unit = {
      TitleInput.setText(member.title.getOrElse(""))
      RealNameInput.setText(member.realname)
      UsernameInput.setText(member.member_name)
      EmailInput.setText(member.email)
      MobileInput.setText(member.mobile.getOrElse(""))
      CountryInput.setText(member.country)
      CompanyInput.setText(member.company.getOrElse(""))
      ProfessionInput.setText(member.profession.getOrElse(""))
      StudentUntilInput.setText(member.student_until.getOrElse(""))
      LastSeenInput.setText(member.lastseen.filter(_.trim.nonEmpty).map(ls => new MyDate(ls).toHumanReadableWithTime()).getOrElse(""))
    }

    def clear(): Unit = {
      List(TitleInput, RealNameInput, UsernameInput, EmailInput, MobileInput, CountryInput, CompanyInput, ProfessionInput, StudentUntilInput, LastSeenInput)
        .foreach(_.setText(""))
    }

    def apply() = {
      form(id := getId(),
        fieldRow("Title:", TitleInput),
        fieldRow("Real name:", RealNameInput),
        fieldRow("Username:", UsernameInput),
        fieldRow("E-Mail:", EmailInput),
        fieldRow("Mobile:", MobileInput),
        fieldRow("Country:", CountryInput),
        fieldRow("Company:", CompanyInput),
        fieldRow("Profession:", ProfessionInput),
        fieldRow("Student until:", StudentUntilInput),
        fieldRow("Last seen:", LastSeenInput),
        div(cls := "d-flex flex-row-reverse mt-4",
          SubmitButton(),
          CancelButton()
        )
      )
    }
  }

  def apply() = {
    div(cls := "modal fade", tabindex := "-1", role := "dialog", id := getId(),
      onshow := { (event: Event) =>
        currentMember match {
          case Some(member) => Form.setFromMember(member)
          case None => Form.clear()
        }
        Form.SubmitButton.disable()
      },
      div(cls := "modal-dialog modal-dialog-centered", role := "document", style := "width: 95%; max-width: 680px;",
        div(cls := "modal-content",
          div(cls := "modal-header",
            h5(cls := "modal-title", "Settings"),
            CloseButton()
          ),
          div(cls := "modal-body",
            Form()
          )
        )
      )
    )
  }

}
