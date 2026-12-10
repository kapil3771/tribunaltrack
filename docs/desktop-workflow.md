# Connect the desktop app and open a case

Use the JavaFX desktop client with an account issued by the deployment administrator. The installed app defaults to the hosted server. [Desktop downloads](https://github.com/kapil3771/tribunaltrack/releases)

## Connect and sign in

1. Open **Server settings…** on the sign-in screen and check the server address. For the hosted deployment, use `https://tribunaltrack-api.onrender.com`. The desktop app saves the address for the current operating system user.
2. If you received an activation code, choose **Activate account…** and follow the prompts.
3. Enter your TribunalTrack username and password and choose **Sign in**.

If the deployment cannot be reached, check the address and open its health endpoint. The hosted endpoint reports `UP` when the API is healthy. [Hosted API health](https://tribunaltrack-api.onrender.com/actuator/health)

## Find a case and verify the result

1. Select **Cases** in the sidebar to open the **Case Registry**.
2. In **Search cases…**, enter the case ID or FIR number. Use **Status** to narrow the results. The desktop app applies both filters to the cases already loaded from the server. Click **Refresh** to reload the list from the server.
3. Select a result and click **Open case**, or double-click the row.
4. Open **Case Details** and check that the Case ID and FIR Number match the row you selected. Use the workspace tabs to open related documents, forms, or awards according to your permissions.
5. Select **Back to Cases** to return to the registry.

For a walkthrough, use an account with access to a synthetic case. Search for that case by its FIR number, apply its status filter, then open it and compare the identifiers in the list and workspace.
